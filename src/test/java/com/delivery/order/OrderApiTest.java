package com.delivery.order;

import static com.delivery.support.ApiClient.ONE_ITEM;
import static com.delivery.support.ApiClient.read;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.delivery.IntegrationTest;
import com.delivery.support.ApiClient;
import com.delivery.support.ApiClient.Actor;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
class OrderApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private ApiClient api;
    private Actor customer;
    private Actor restaurant;

    @BeforeEach
    void createActors() throws Exception {
        api = new ApiClient(mockMvc);
        customer = api.customer();
        restaurant = api.restaurant();
    }

    @Test
    void placedOrderHasIdStatusAndTotal() throws Exception {
        String id = read(api.placeOrder(customer, restaurant, "key-1", ONE_ITEM)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PLACED"))
                .andExpect(jsonPath("$.total").value(250.5))
                .andExpect(jsonPath("$.payment_status").value("PENDING")), "$.id");

        for (Actor participant : List.of(customer, restaurant)) {
            api.getOrder(participant, id).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id));
        }
    }

    @Test
    void repeatedRequestReturnsTheOriginalOrder() throws Exception {
        String id = read(api.placeOrder(customer, restaurant, "key-1", ONE_ITEM), "$.id");

        api.placeOrder(customer, restaurant, "key-1", ONE_ITEM)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id));
        api.placeOrder(customer, restaurant, "key-1", "[{\"name\": \"Dosa\", \"quantity\": 1, \"price\": 80}]")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("IDEMPOTENCY_KEY_REUSED"));
    }

    @Test
    void differentCustomersCanUseTheSameKey() throws Exception {
        api.placeOrder(customer, restaurant, "key-1", ONE_ITEM).andExpect(status().isCreated());
        api.placeOrder(api.customer(), restaurant, "key-1", ONE_ITEM).andExpect(status().isCreated());
    }

    @Test
    void simultaneousRequestsCreateOnlyOneOrder() throws Exception {
        Callable<String> request = () -> read(api.placeOrder(customer, restaurant, "key-1", ONE_ITEM), "$.id");
        try (ExecutorService executor = Executors.newFixedThreadPool(20)) {
            for (Future<String> result : executor.invokeAll(Stream.generate(() -> request).limit(20).toList())) {
                assertThat(result.get()).isNotNull();
            }
        }

        Integer orders = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM orders WHERE customer_id = ?", Integer.class, UUID.fromString(customer.id()));
        assertThat(orders).isEqualTo(1);
    }

    @Test
    void invalidOrdersAreRejected() throws Exception {
        api.placeOrder(customer, restaurant, " ", ONE_ITEM)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("IDEMPOTENCY_KEY_REQUIRED"));
        api.placeOrder(customer, restaurant, "key-1", "[{\"name\": \"\", \"quantity\": 0, \"price\": -1}]")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details[*].field",
                        contains("items[0].name", "items[0].price", "items[0].quantity")));
        api.placeOrder(customer, restaurant, "key-1", "[{\"name\": \"Dosa\", \"quantity\": 2.9, \"price\": 80}]")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("MALFORMED_REQUEST"));
        api.placeOrder(customer, new Actor(UUID.randomUUID().toString(), ""), "key-1", ONE_ITEM)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("RESTAURANT_NOT_FOUND"));
    }

    @Test
    void onlyCustomersPlaceOrdersAndOnlyParticipantsSeeThem() throws Exception {
        api.placeOrder(restaurant, restaurant, "key-1", ONE_ITEM)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));

        String id = api.newOrder(customer, restaurant);
        for (Actor stranger : List.of(api.customer(), api.restaurant(), api.rider())) {
            api.getOrder(stranger, id).andExpect(status().isForbidden());
            api.changeStatus(stranger, id, "CANCELLED").andExpect(status().isForbidden());
        }
        api.getOrder(customer, UUID.randomUUID().toString())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("ORDER_NOT_FOUND"));
    }

    @Test
    void restaurantPreparesAPaidOrder() throws Exception {
        String id = api.newOrder(customer, restaurant);
        api.changeStatus(restaurant, id, "ACCEPTED")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("PAYMENT_REQUIRED"));

        api.pay(id, "250.50").andExpect(status().isOk());
        api.changeStatus(restaurant, id, "ACCEPTED")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));
        api.changeStatus(restaurant, id, "READY").andExpect(jsonPath("$.status").value("READY"));

        api.changeStatus(restaurant, id, "DELIVERED")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("ILLEGAL_TRANSITION"));
        assertThat(historyOf(id)).containsExactly("PLACED", "ACCEPTED", "READY");
    }

    private List<String> historyOf(String orderId) {
        return jdbcTemplate.queryForList(
                "SELECT status FROM order_status_history WHERE order_id = ? ORDER BY id",
                String.class, UUID.fromString(orderId));
    }
}
