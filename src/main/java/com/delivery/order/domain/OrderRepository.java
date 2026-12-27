package com.delivery.order.domain;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public interface OrderRepository {

    /** Returns false, and stores nothing, when the customer has already used the key. */
    boolean insertIfKeyIsUnused(Order order, String idempotencyKey);

    Optional<Order> findByIdempotencyKey(UUID customerId, String idempotencyKey);

    Optional<Order> findById(UUID id);

    /** Newest first. */
    List<UUID> findRecentIds(UUID customerId, int limit);

    /** Finds paid orders that have not ended, oldest first. */
    List<UUID> findOldestInProgressIds(int limit);

    /** Blocks other changes to the order until the current transaction ends. */
    Optional<Order> findByIdForUpdate(UUID id);

    void update(Order order);

    void recordStatus(Order order, @Nullable UUID changedBy, Instant changedAt);
}
