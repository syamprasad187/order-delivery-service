package com.delivery.payment.domain;

import java.time.Instant;

public interface PaymentEventRepository {

    /** Returns false when the event was already recorded. */
    boolean insertIfNew(PaymentEvent event, Instant receivedAt);
}
