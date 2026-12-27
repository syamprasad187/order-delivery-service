package com.delivery.dispatch.domain;

import java.util.UUID;

/** {@code timedOut} is decided by the database clock, which every server shares. */
public record Offer(UUID id, UUID orderId, UUID riderId, OfferStatus status, boolean timedOut) {
}
