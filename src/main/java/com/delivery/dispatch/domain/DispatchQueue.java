package com.delivery.dispatch.domain;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

/** Orders waiting for a rider. */
public interface DispatchQueue {

    void add(UUID orderId);

    /**
     * Takes the next due order and hides it from other workers for the given time. If the worker crashes, the order
     * becomes due again by itself.
     */
    Optional<UUID> claimNext(Duration hiddenFor);

    void postpone(UUID orderId, Duration delay);

    void remove(UUID orderId);
}
