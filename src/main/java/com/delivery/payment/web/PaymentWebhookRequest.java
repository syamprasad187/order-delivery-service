package com.delivery.payment.web;

import com.delivery.payment.domain.PaymentEvent;
import com.delivery.shared.validation.PlainText;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;

record PaymentWebhookRequest(
        @NotBlank @Size(max = 255) @PlainText String id,
        @NotBlank String type,
        @NotNull @Valid Data data) {

    PaymentEvent toPaymentEvent() {
        return new PaymentEvent(id, data.orderId(), data.amount());
    }

    record Data(@NotNull UUID orderId, @NotNull @Digits(integer = 10, fraction = 2) BigDecimal amount) {
    }
}
