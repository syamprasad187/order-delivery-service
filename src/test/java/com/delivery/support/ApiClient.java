package com.delivery.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Calls the API the way a real client would. */
public class ApiClient {

    public static final String ONE_ITEM = "[{\"name\": \"Biryani\", \"quantity\": 2, \"price\": 125.25}]";
    private static final String WEBHOOK_SECRET = "test-webhook-secret";

    private final MockMvc mockMvc;

    public ApiClient(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    public record Actor(String id, String token) {
    }

    public Actor customer() throws Exception {
        return actor("customers");
    }

    public Actor restaurant() throws Exception {
        return actor("restaurants");
    }

    public Actor rider() throws Exception {
        return actor("riders");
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

    private Actor actor(String kind) throws Exception {
        ResultActions result = mockMvc.perform(json(
                post("/api/eval/actors"), "{\"%s\": 1, \"near\": {\"lat\": 17.44, \"lng\": 78.35}}".formatted(kind)));
        return new Actor(read(result, "$." + kind + "[0].id"), read(result, "$." + kind + "[0].token"));
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static String bearer(Actor user) {
        return "Bearer " + user.token();
    }
}
