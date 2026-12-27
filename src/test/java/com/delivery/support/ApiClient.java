package com.delivery.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Calls the API the way a real client would. Each client works in its own area, so tests do not share riders. */
public class ApiClient {

    public static final String ONE_ITEM = "[{\"name\": \"Biryani\", \"quantity\": 2, \"price\": 125.25}]";
    private static final String WEBHOOK_SECRET = "test-webhook-secret";

    private final MockMvc mockMvc;
    private final double lat = ThreadLocalRandom.current().nextDouble(-60, 60);
    private final double lng = ThreadLocalRandom.current().nextDouble(-170, 170);

    public ApiClient(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    public record Actor(String id, String token) {
    }

    public Actor customer() throws Exception {
        return actors("customers", 1).getFirst();
    }

    public Actor restaurant() throws Exception {
        return actors("restaurants", 1).getFirst();
    }

    public Actor rider() throws Exception {
        return actors("riders", 1).getFirst();
    }

    /** Kind is riders, restaurants or customers. Riders carry up to two orders. */
    public List<Actor> actors(String kind, int count) throws Exception {
        ResultActions result = mockMvc.perform(json(
                post("/api/eval/actors"),
                "{\"%s\": %d, \"near\": {\"lat\": %s, \"lng\": %s}}".formatted(kind, count, lat, lng)));
        List<Map<String, String>> created = read(result, "$." + kind + "[*]['id', 'token']");
        return created.stream().map(actor -> new Actor(actor.get("id"), actor.get("token"))).toList();
    }

    public ResultActions placeOrder(Actor customer, Actor restaurant, String key, String items) throws Exception {
        return mockMvc.perform(json(post("/api/orders"), """
                {"restaurant_id": "%s", "items": %s, "delivery_location": {"lat": 17.45, "lng": 78.36}}
                """.formatted(restaurant.id(), items))
                .header(HttpHeaders.AUTHORIZATION, bearer(customer))
                .header("Idempotency-Key", key));
    }

    /** Places an order for 250.50 and returns its id. */
    public String newOrder(Actor customer, Actor restaurant) throws Exception {
        return read(placeOrder(customer, restaurant, UUID.randomUUID().toString(), ONE_ITEM), "$.id");
    }

    /** Places and pays for an order, and lets the restaurant finish it. */
    public String readyOrder(Actor customer, Actor restaurant) throws Exception {
        String orderId = newOrder(customer, restaurant);
        pay(orderId, "250.50");
        changeStatus(restaurant, orderId, "READY");
        return orderId;
    }

    /** Reports a position the given number of kilometres north of the area's centre. */
    public ResultActions ping(Actor rider, double kilometersAway) throws Exception {
        return mockMvc.perform(json(
                post("/api/riders/" + rider.id() + "/location"),
                "{\"lat\": %s, \"lng\": %s}".formatted(lat + kilometersAway / 111.32, lng))
                .header(HttpHeaders.AUTHORIZATION, bearer(rider)));
    }

    public ResultActions getRider(Actor user, String riderId) throws Exception {
        return mockMvc.perform(get("/api/riders/" + riderId).header(HttpHeaders.AUTHORIZATION, bearer(user)));
    }

    public List<Map<String, String>> offers(Actor rider) throws Exception {
        return read(mockMvc.perform(get("/api/riders/" + rider.id() + "/offers")
                .header(HttpHeaders.AUTHORIZATION, bearer(rider))), "$.offers");
    }

    public ResultActions accept(Actor rider, String offerId) throws Exception {
        return mockMvc.perform(post("/api/riders/" + rider.id() + "/offers/" + offerId + "/accept")
                .header(HttpHeaders.AUTHORIZATION, bearer(rider)));
    }

    public ResultActions ask(Actor user, String question, String orderId) throws Exception {
        String order = orderId == null ? "" : ", \"order_id\": \"" + orderId + "\"";
        return mockMvc.perform(json(
                post("/api/support/ask"), "{\"question\": \"" + question + "\"" + order + "}")
                .header(HttpHeaders.AUTHORIZATION, bearer(user)));
    }

    public ResultActions getDelays(String token) throws Exception {
        return mockMvc.perform(get("/api/support/delays").header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    /** Returns the token. */
    public String logIn(String email, String password) throws Exception {
        return read(mockMvc.perform(json(
                post("/api/auth/login"), "{\"email\": \"%s\", \"password\": \"%s\"}".formatted(email, password))),
                "$.token");
    }

    public ResultActions getOrder(Actor user, String orderId) throws Exception {
        return mockMvc.perform(get("/api/orders/" + orderId).header(HttpHeaders.AUTHORIZATION, bearer(user)));
    }

    public ResultActions changeStatus(Actor user, String orderId, String status) throws Exception {
        return mockMvc.perform(json(
                post("/api/orders/" + orderId + "/status"), "{\"status\": \"%s\"}".formatted(status))
                .header(HttpHeaders.AUTHORIZATION, bearer(user)));
    }

    public ResultActions pay(String orderId, String amount) throws Exception {
        String body = paymentEvent("evt_" + UUID.randomUUID(), orderId, amount);
        return sendWebhook(body, signature(Instant.now(), body));
    }

    public ResultActions sendWebhook(String body, String signature) throws Exception {
        return mockMvc.perform(json(post("/api/payments/webhook"), body).header("X-Signature", signature));
    }

    public static String paymentEvent(String eventId, String orderId, String amount) {
        return """
                {"id": "%s", "type": "payment.succeeded", "data": {"order_id": "%s", "amount": %s}}
                """.formatted(eventId, orderId, amount);
    }

    public static String signature(Instant signedAt, String body) throws GeneralSecurityException {
        long timestamp = signedAt.getEpochSecond();
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(WEBHOOK_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] hash = mac.doFinal((timestamp + "." + body).getBytes(StandardCharsets.UTF_8));
        return "t=" + timestamp + ",v1=" + HexFormat.of().formatHex(hash);
    }

    public static <T> T read(ResultActions result, String path) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), path);
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static String bearer(Actor user) {
        return "Bearer " + user.token();
    }
}
