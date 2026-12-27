package com.delivery.dispatch.domain;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OfferRepository {

    void insertPending(UUID orderId, UUID riderId, Duration timeout);

    Optional<Offer> findById(UUID id);

    /** Finds the offer that is pending or accepted. An order never has more than one. */
    Optional<Offer> findLive(UUID orderId);

    /** Finds the offers a rider can still accept, oldest first. */
    List<Offer> findOpen(UUID riderId);

    void updateStatus(UUID id, OfferStatus status);

    /**
     * Picks a nearby rider who has a free slot. Riders who were offered this order less often come first, and the
     * given order decides between equals.
     */
    Optional<UUID> findBestAvailable(UUID orderId, List<UUID> nearbyRiders);
}
