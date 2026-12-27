package com.delivery.rider.domain;

import com.delivery.shared.geo.GeoPoint;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** The latest position of every online rider. */
public interface RiderLocationStore {

    void saveAll(List<RiderLocation> locations, Instant seenAt);

    /** Finds a rider only if they were seen after the given time. */
    Optional<GeoPoint> find(UUID riderId, Instant seenAfter);

    /** Finds riders seen after the given time, nearest first. */
    List<UUID> findNearest(GeoPoint center, double radiusMeters, Instant seenAfter);

    void removeNotSeenSince(Instant cutoff);
}
