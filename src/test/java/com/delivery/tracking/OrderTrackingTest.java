package com.delivery.tracking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.delivery.IntegrationTest;
import com.delivery.support.ApiClient;
import com.delivery.support.ApiClient.Actor;
import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class OrderTrackingTest {

    @LocalServerPort
    private int port;

    @Autowired
    private MockMvc mockMvc;

    private final HttpClient http = HttpClient.newHttpClient();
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
    void customerSeesStatusPositionAndEstimateUntilDelivery() throws Exception {
        Actor rider = api.rider();
        String orderId = api.newOrder(customer, restaurant);
        List<Map<String, Object>> updates = new CopyOnWriteArrayList<>();
        CompletableFuture<Void> stream = follow(orderId, updates);

        awaitUpdate(updates, update -> update.get("status").equals("PLACED"));
        api.pay(orderId, "250.50");
        awaitUpdate(updates, update -> update.get("status").equals("ACCEPTED"));

        api.ping(rider, 3);
        api.changeStatus(restaurant, orderId, "READY");
        await().until(() -> !api.offers(rider).isEmpty());
        api.accept(rider, api.offers(rider).getFirst().get("offer_id"));
        Map<String, Object> assigned = awaitUpdate(updates, update -> update.get("rider_location") != null);
        assertThat(assigned).containsEntry("rider_id", rider.id()).containsEntry("status", "READY");

        api.ping(rider, 0);
        awaitUpdate(updates, update -> update.get("rider_location") != null && eta(update) < eta(assigned));

        api.changeStatus(rider, orderId, "PICKED_UP");
        awaitUpdate(updates, update -> update.get("status").equals("PICKED_UP"));
        api.changeStatus(rider, orderId, "DELIVERED");
        await().until(stream::isDone);
        assertThat(updates.getLast()).containsEntry("status", "DELIVERED").containsEntry("eta_seconds", null);
    }

    @Test
    void onlyParticipantsWithAValidTokenCanFollow() throws Exception {
        String orderId = api.newOrder(customer, restaurant);

        assertThat(statusOf("/api/orders/" + orderId + "/track?access_token=" + api.customer().token())).isEqualTo(403);
        assertThat(statusOf("/api/orders/" + orderId + "/track")).isEqualTo(401);
        assertThat(statusOf("/api/orders/" + orderId + "?access_token=" + customer.token())).isEqualTo(401);
    }

    /** Needs more streams than there are database connections. */
    @Test
    void manyStreamsDoNotBlockEachOther() throws Exception {
        String orderId = api.newOrder(customer, restaurant);
        List<Map<String, Object>> updates = new CopyOnWriteArrayList<>();
        int followers = 60;
        for (int follower = 0; follower < followers; follower++) {
            follow(orderId, updates);
        }
        await().until(() -> updates.size() >= followers);

        api.pay(orderId, "250.50");

        await().until(() -> updates.stream()
                .filter(update -> update.get("status").equals("ACCEPTED"))
                .count() >= followers);
    }

    private CompletableFuture<Void> follow(String orderId, List<Map<String, Object>> updates) {
        return http.sendAsync(
                        request("/api/orders/" + orderId + "/track?access_token=" + customer.token()),
                        HttpResponse.BodyHandlers.ofLines())
                .thenAccept(response -> response.body()
                        .filter(line -> line.startsWith("data:"))
                        .forEach(line -> updates.add(JsonPath.read(line.substring("data:".length()), "$"))));
    }

    private int statusOf(String path) throws Exception {
        return http.send(request(path), HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private HttpRequest request(String path) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Accept", "text/event-stream")
                .build();
    }

    private static Map<String, Object> awaitUpdate(
            List<Map<String, Object>> updates, Predicate<Map<String, Object>> condition) {
        await().until(() -> updates.stream().anyMatch(condition));
        return updates.stream().filter(condition).findFirst().orElseThrow();
    }

    private static int eta(Map<String, Object> update) {
        return (int) update.get("eta_seconds");
    }
}
