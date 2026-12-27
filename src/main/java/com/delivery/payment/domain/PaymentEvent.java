package com.delivery.payment.domain;

import java.math.BigDecimal;
import java.util.UUID;

/** A successful payment reported by the provider. */
public record PaymentEvent(String id, UUID orderId, BigDecimal amount) {
}
