package com.delivery.support.domain;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** When an order reached each step, and how the search for a rider went. */
public record OrderProgress(
        @Nullable Instant acceptedAt,
        @Nullable Instant readyAt,
        @Nullable Instant riderAssignedAt,
        @Nullable Instant pickedUpAt,
        @Nullable Instant deliveredAt,
        boolean offerPending,
        int missedOffers) {
}
