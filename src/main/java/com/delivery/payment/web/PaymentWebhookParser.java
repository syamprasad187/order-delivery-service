package com.delivery.payment.web;

import com.delivery.payment.domain.PaymentEvent;
import com.delivery.shared.error.ApplicationException;
import com.delivery.shared.error.ErrorCategory;
import jakarta.validation.Validator;
import java.util.Optional;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Reads a webhook from its raw bytes, because the signature covers exactly those bytes. */
@Component
class PaymentWebhookParser {

    private static final String PAYMENT_SUCCEEDED = "payment.succeeded";

    private final JsonMapper jsonMapper;
    private final Validator validator;

    PaymentWebhookParser(JsonMapper jsonMapper, Validator validator) {
        this.jsonMapper = jsonMapper;
        this.validator = validator;
    }

    /** Returns nothing for event types that this service does not handle. */
    Optional<PaymentEvent> parse(byte[] body) {
        try {
            JsonNode json = jsonMapper.readTree(body);
            if (!PAYMENT_SUCCEEDED.equals(json.path("type").asString(""))) {
                return Optional.empty();
            }
            PaymentWebhookRequest request = jsonMapper.treeToValue(json, PaymentWebhookRequest.class);
            if (!validator.validate(request).isEmpty()) {
                throw malformed();
            }
            return Optional.of(request.toPaymentEvent());
        } catch (JacksonException exception) {
            throw malformed();
        }
    }

    private static ApplicationException malformed() {
        return new ApplicationException(
                ErrorCategory.INVALID, "MALFORMED_REQUEST", "The body is not a valid payment event");
    }
}
