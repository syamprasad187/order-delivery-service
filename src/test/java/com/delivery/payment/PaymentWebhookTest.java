package com.delivery.payment;

import static com.delivery.support.ApiClient.paymentEvent;
import static com.delivery.support.ApiClient.signature;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.delivery.IntegrationTest;
import com.delivery.support.ApiClient;
import com.delivery.support.ApiClient.Actor;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
class PaymentWebhookTest {

    @Autowired
    private MockMvc mockMvc;

    private ApiClient api;
    private Actor customer;
    private String orderId;

    @BeforeEach
    void placeOrder() throws Exception {
        api = new ApiClient(mockMvc);
        customer = api.customer();
        orderId = api.newOrder(customer, api.restaurant());
    }

    @Test
    void validPaymentAcceptsTheOrder() throws Exception {
        api.pay(orderId, "250.5").andExpect(status().isOk()).andExpect(jsonPath("$.received").value(true));

        assertOrder("ACCEPTED", "PAID");
    }

    @Test
    void replayedEventChangesNothingAndCannotPayAnotherOrder() throws Exception {
        String eventId = "evt_" + UUID.randomUUID();
        String event = paymentEvent(eventId, orderId, "250.50");
        for (int delivery = 0; delivery < 3; delivery++) {
            api.sendWebhook(event, signature(Instant.now(), event)).andExpect(status().isOk());
        }
        assertOrder("ACCEPTED", "PAID");

        orderId = api.newOrder(customer, api.restaurant());
        String reusedId = paymentEvent(eventId, orderId, "250.50");
        api.sendWebhook(reusedId, signature(Instant.now(), reusedId)).andExpect(status().isOk());
        assertOrder("PLACED", "PENDING");
    }

    @Test
    void forgedChangedAndOldWebhooksAreRejected() throws Exception {
        String event = paymentEvent("evt_forged", orderId, "250.50");
        String changedEvent = paymentEvent("evt_forged", orderId, "1.00");
        String valid = signature(Instant.now(), event);

        assertRejected(event, "t=" + Instant.now().getEpochSecond() + ",v1=" + "0".repeat(64));
        assertRejected(changedEvent, valid);
        assertRejected(event, signature(Instant.now().minusSeconds(301), event));
        assertRejected(event, signature(Instant.now().plusSeconds(400), event));
        assertOrder("PLACED", "PENDING");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "nonsense", "t=1", "v1=abc", "t=abc,v1=def", "t=99999999999999999999,v1=00"})
    void malformedSignatureHeadersAreRejected(String header) throws Exception {
        assertRejected(paymentEvent("evt_header", orderId, "250.50"), header);
    }

    @Test
    void wrongAmountIsRejectedAndTheSameEventCanBeCorrected() throws Exception {
        String eventId = "evt_" + UUID.randomUUID();
        String wrong = paymentEvent(eventId, orderId, "1.00");
        api.sendWebhook(wrong, signature(Instant.now(), wrong))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("AMOUNT_MISMATCH"));
        assertOrder("PLACED", "PENDING");

        String correct = paymentEvent(eventId, orderId, "250.50");
        api.sendWebhook(correct, signature(Instant.now(), correct)).andExpect(status().isOk());
        assertOrder("ACCEPTED", "PAID");
    }

    @Test
    void latePaymentForACancelledOrderBecomesARefund() throws Exception {
        api.changeStatus(customer, orderId, "CANCELLED").andExpect(status().isOk());

        api.pay(orderId, "250.50").andExpect(status().isOk());

        assertOrder("CANCELLED", "REFUND_DUE");
    }

    @Test
    void unknownOrdersEventsAndBrokenBodiesAreHandled() throws Exception {
        api.pay(UUID.randomUUID().toString(), "250.50").andExpect(status().isNotFound());

        String otherType = "{\"id\": \"evt_1\", \"type\": \"payment.failed\", \"data\": {}}";
        api.sendWebhook(otherType, signature(Instant.now(), otherType)).andExpect(status().isOk());

        for (String broken : new String[] {"{", "{\"id\": \"evt_2\", \"type\": \"payment.succeeded\"}"}) {
            api.sendWebhook(broken, signature(Instant.now(), broken))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("MALFORMED_REQUEST"));
        }
    }

    private void assertRejected(String body, String signature) throws Exception {
        api.sendWebhook(body, signature)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("INVALID_SIGNATURE"));
    }

    private void assertOrder(String status, String paymentStatus) throws Exception {
        api.getOrder(customer, orderId)
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.payment_status").value(paymentStatus));
    }
}
