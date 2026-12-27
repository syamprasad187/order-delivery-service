package com.delivery.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.delivery.IntegrationTest;
import com.delivery.support.ApiClient.Actor;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** Talks to a stand-in for Gemini, so the tests need no key and always get the same replies. */
@IntegrationTest
class SupportApiTest {

    private static final List<String> REQUESTS = new CopyOnWriteArrayList<>();
    private static final HttpServer GEMINI = startGemini();
    private static volatile Function<String, String> reply;

    @Autowired
    private MockMvc mockMvc;

    private ApiClient api;
    private Actor customer;
    private String orderId;

    @DynamicPropertySource
    static void useStandIn(DynamicPropertyRegistry registry) {
        registry.add("app.support.gemini.base-url", () -> "http://localhost:" + GEMINI.getAddress().getPort());
        registry.add("app.support.gemini.api-key", () -> "test-key");
    }

    @AfterAll
    static void stopGemini() {
        GEMINI.stop(0);
    }

    @BeforeEach
    void placeOrder() throws Exception {
        REQUESTS.clear();
        api = new ApiClient(mockMvc);
        customer = api.customer();
        orderId = api.newOrder(customer, api.restaurant());
    }

    @Test
    void assistantAnswersFromTheReportItLookedUp() throws Exception {
        reply = request -> request.contains("functionResponse")
                ? part("{\"text\": \"It is waiting for payment.\"}")
                : part("{\"functionCall\": {\"id\": \"c1\", \"name\": \"get_order_report\", \"args\": {\"order_id\": \""
                        + orderId + "\"}}, \"thoughtSignature\": \"signed\"}");

        api.ask(customer, "Where is my order?", orderId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("It is waiting for payment."))
                .andExpect(jsonPath("$.written_by_ai").value(true))
                .andExpect(jsonPath("$.report.status").value("PLACED"));
        assertThat(REQUESTS.getLast()).contains("\"signed\"", "The order is waiting for payment.");
    }

    @Test
    void factsAreGivenDirectlyWhenTheAssistantFailsOrSkipsTheLookup() throws Exception {
        for (String unusable : new String[] {null, part("{\"text\": \"It was delivered yesterday!\"}")}) {
            reply = request -> unusable;
            api.ask(customer, "Where is my order?", null)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.written_by_ai").value(false))
                    .andExpect(jsonPath("$.report.order_id").value(orderId))
                    .andExpect(jsonPath("$.report.status").value("PLACED"));
        }
    }

    @Test
    void assistantCannotReadOrdersOfOtherCustomers() throws Exception {
        reply = request -> request.contains("functionResponse")
                ? part("{\"text\": \"I cannot find it.\"}")
                : part("{\"functionCall\": {\"name\": \"get_order_report\", \"args\": {\"order_id\": \""
                        + orderId + "\"}}}");
        Actor stranger = api.customer();

        api.ask(stranger, "Where is order " + orderId + "?", null).andExpect(jsonPath("$.report").isEmpty());
        assertThat(REQUESTS.getLast()).contains("No such order").doesNotContain("waiting for payment");
        api.ask(stranger, "Where is my order?", orderId).andExpect(status().isForbidden());
    }

    @Test
    void unrelatedQuestionsAreDeclined() throws Exception {
        reply = request -> request.contains("functionResponse")
                ? part("{\"text\": \"Paris.\"}")
                : part("{\"functionCall\": {\"name\": \"decline_unrelated_question\", \"args\": {}}}");

        api.ask(customer, "What is the capital of France?", null)
                .andExpect(jsonPath("$.answer").value("I can only help with questions about your orders."))
                .andExpect(jsonPath("$.report").isEmpty());
    }

    @Test
    void questionsAreLimitedPerUser() throws Exception {
        reply = request -> null;
        for (int question = 0; question < 20; question++) {
            api.ask(customer, "Where is my order?", orderId).andExpect(status().isOk());
        }

        api.ask(customer, "Where is my order?", orderId).andExpect(status().isTooManyRequests());
        api.ask(api.customer(), "Where is my order?", null).andExpect(status().isOk());
    }

    @Test
    void onlyAdminsSeeTheDelayList() throws Exception {
        api.getDelays(customer.token()).andExpect(status().isForbidden());
        api.getDelays(api.logIn("admin@demo.test", "demo-password")).andExpect(status().isOk());
    }

    private static String part(String part) {
        return "{\"candidates\": [{\"content\": {\"role\": \"model\", \"parts\": [" + part + "]}}]}";
    }

    /** Answers 429, as Gemini does when the free quota is used up, unless a reply is set. */
    private static HttpServer startGemini() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/", exchange -> {
                String request = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                REQUESTS.add(request);
                String answer = reply.apply(request);
                byte[] body = (answer == null ? "{}" : answer).getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(answer == null ? 429 : 200, body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
