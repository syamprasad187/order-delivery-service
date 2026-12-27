package com.delivery.dispatch.application;

import static com.delivery.support.ApiClient.read;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.delivery.IntegrationTest;
import com.delivery.support.ApiClient;
import com.delivery.support.ApiClient.Actor;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
class DispatchTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private StringRedisTemplate redis;

    @Autowired
    private DispatchWorker worker;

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
    void nearestRiderDeliversTheOrderAndIsFreeAgain() throws Exception {
        Actor near = riderAt(1);
        Actor far = riderAt(4);
        String orderId = api.readyOrder(customer, restaurant);

        String offerId = awaitOffer(near, orderId);
        assertThat(api.offers(far)).isEmpty();
        api.accept(far, offerId).andExpect(status().isNotFound());
        api.accept(near, offerId).andExpect(status().isOk()).andExpect(jsonPath("$.order_id").value(orderId));
        api.accept(near, offerId).andExpect(status().isOk());
        api.getOrder(customer, orderId).andExpect(jsonPath("$.rider_id").value(near.id()));
        assertThat(slotsInUse(near)).isEqualTo(1);

        api.changeStatus(far, orderId, "PICKED_UP").andExpect(status().isForbidden());
        api.changeStatus(near, orderId, "PICKED_UP").andExpect(status().isOk());
        api.changeStatus(near, orderId, "DELIVERED").andExpect(status().isOk());
        assertThat(slotsInUse(near)).isZero();
    }

    @Test
    void unansweredOfferMovesToTheNextRiderAndCannotBeAcceptedLate() throws Exception {
        Actor near = riderAt(1);
        Actor far = riderAt(4);
        String orderId = api.readyOrder(customer, restaurant);
        String missedOffer = awaitOffer(near, orderId);

        letOfferTimeOut(orderId);

        api.accept(near, missedOffer)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("OFFER_EXPIRED"));
        api.accept(far, awaitOffer(far, orderId)).andExpect(status().isOk());
        api.accept(near, missedOffer).andExpect(status().isConflict());
        assertThat(slotsInUse(near)).isZero();
        api.getOrder(customer, orderId).andExpect(jsonPath("$.rider_id").value(far.id()));
    }

    @Test
    void ridersWhoAreFarAwayOrSilentGetNoOffer() throws Exception {
        riderAt(10);
        Actor silent = riderAt(1);
        redis.opsForZSet().add("riders:last-seen", silent.id(), System.currentTimeMillis() - 61_000);
        String orderId = api.readyOrder(customer, restaurant);

        await().during(Duration.ofSeconds(1)).until(() -> offersMade(orderId) == 0);

        api.ping(silent, 1);
        awaitOffer(silent, orderId);
    }

    @Test
    void riderIsNeverOfferedMoreThanTheyCanCarry() throws Exception {
        Actor rider = riderAt(1);
        for (int order = 0; order < 3; order++) {
            api.readyOrder(customer, restaurant);
        }

        await().until(() -> api.offers(rider).size() == 2);
        await().during(Duration.ofSeconds(1)).until(() -> api.offers(rider).size() == 2);
    }

    @Test
    void cancellingAnOrderFreesTheRider() throws Exception {
        Actor rider = riderAt(1);
        String offered = api.readyOrder(customer, restaurant);
        String offerId = awaitOffer(rider, offered);
        api.changeStatus(restaurant, offered, "CANCELLED").andExpect(status().isOk());
        api.accept(rider, offerId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("OFFER_CANCELLED"));

        String accepted = api.readyOrder(customer, restaurant);
        api.accept(rider, awaitOffer(rider, accepted)).andExpect(status().isOk());
        api.changeStatus(restaurant, accepted, "CANCELLED").andExpect(status().isOk());

        assertThat(slotsInUse(rider)).isZero();
    }

    @Test
    void parallelDispatchNeverAssignsTwiceOrExceedsCapacity() throws Exception {
        List<Actor> riders = api.actors("riders", 10);
        int orderCount = 60;
        List<Callable<Void>> tasks = new ArrayList<>();
        for (int order = 0; order < orderCount; order++) {
            tasks.add(() -> {
                api.readyOrder(customer, restaurant);
                return null;
            });
        }
        // Each rider uses two phones at once, and four more workers compete with the scheduled one.
        for (Actor rider : riders) {
            tasks.add(() -> deliverEverything(rider, orderCount));
            tasks.add(() -> deliverEverything(rider, orderCount));
        }
        for (int extraWorker = 0; extraWorker < 4; extraWorker++) {
            tasks.add(() -> keepDispatching(orderCount));
        }

        try (ExecutorService executor = Executors.newFixedThreadPool(tasks.size())) {
            for (Future<Void> result : executor.invokeAll(tasks)) {
                result.get();
            }
        }

        assertThat(deliveredOrders()).isEqualTo(orderCount);
        assertThat(count("""
                SELECT count(*) FROM (
                    SELECT order_id FROM offers JOIN orders ON orders.id = order_id
                    WHERE restaurant_id = ? AND offers.status = 'ACCEPTED'
                    GROUP BY order_id HAVING count(*) = 1) AS assigned_once
                """, restaurant.id())).isEqualTo(orderCount);
        for (Actor rider : riders) {
            assertThat(slotsInUse(rider)).isZero();
            assertThat(mostOrdersCarriedAtOnce(rider)).isLessThanOrEqualTo(2);
        }
    }

    private Void deliverEverything(Actor rider, int orderCount) throws Exception {
        long deadline = System.nanoTime() + Duration.ofSeconds(60).toNanos();
        while (deliveredOrders() < orderCount && System.nanoTime() < deadline) {
            for (Map<String, String> offer : api.offers(rider)) {
                if (api.accept(rider, offer.get("offer_id")).andReturn().getResponse().getStatus() == 200) {
                    api.changeStatus(rider, offer.get("order_id"), "PICKED_UP");
                    api.changeStatus(rider, offer.get("order_id"), "DELIVERED");
                }
            }
        }
        return null;
    }

    private Void keepDispatching(int orderCount) {
        long deadline = System.nanoTime() + Duration.ofSeconds(60).toNanos();
        while (deliveredOrders() < orderCount && System.nanoTime() < deadline) {
            worker.dispatchDueOrders();
        }
        return null;
    }

    private Actor riderAt(double kilometersAway) throws Exception {
        Actor rider = api.rider();
        api.ping(rider, kilometersAway).andExpect(status().isOk());
        return rider;
    }

    private String awaitOffer(Actor rider, String orderId) {
        return await().until(
                () -> api.offers(rider).stream()
                        .filter(offer -> offer.get("order_id").equals(orderId))
                        .map(offer -> offer.get("offer_id"))
                        .findFirst().orElse(null),
                offerId -> offerId != null);
    }

    private void letOfferTimeOut(String orderId) {
        UUID id = UUID.fromString(orderId);
        jdbcTemplate.update("UPDATE offers SET expires_at = clock_timestamp() WHERE order_id = ?", id);
        jdbcTemplate.update("UPDATE dispatch_queue SET run_at = clock_timestamp() WHERE order_id = ?", id);
    }

    private int slotsInUse(Actor rider) throws Exception {
        return read(api.getRider(rider, rider.id()), "$.slots_in_use");
    }

    private int offersMade(String orderId) {
        return count("SELECT count(*) FROM offers WHERE order_id = ?", orderId);
    }

    private int deliveredOrders() {
        return count("SELECT count(*) FROM orders WHERE restaurant_id = ? AND status = 'DELIVERED'", restaurant.id());
    }

    /** Rebuilds from the recorded times how many orders the rider was carrying whenever they picked one up. */
    private int mostOrdersCarriedAtOnce(Actor rider) {
        return count("""
                WITH trips AS (
                    SELECT max(changed_at) FILTER (WHERE history.status = 'PICKED_UP') AS started,
                           max(changed_at) FILTER (WHERE history.status = 'DELIVERED') AS ended
                    FROM order_status_history AS history JOIN orders ON orders.id = order_id
                    WHERE rider_id = ? GROUP BY order_id)
                SELECT coalesce(max(carried), 0) FROM (
                    SELECT count(*) AS carried
                    FROM trips AS trip JOIN trips AS other
                      ON other.started <= trip.started AND other.ended > trip.started
                    GROUP BY trip.started) AS pickups
                """, rider.id());
    }

    private int count(String sql, String id) {
        return jdbcTemplate.queryForObject(sql, Integer.class, UUID.fromString(id));
    }
}
