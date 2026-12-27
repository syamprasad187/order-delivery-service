package com.delivery.rider.application;

import com.delivery.rider.domain.RiderLocation;
import com.delivery.rider.domain.RiderLocationStore;
import com.delivery.shared.geo.GeoPoint;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/** Tracks where riders are. A rider who stays silent for a minute counts as offline. */
@Service
public class RiderLocationService {

    private static final Duration SILENCE_LIMIT = Duration.ofSeconds(60);

    private final RiderLocationStore locations;
    private final Clock clock;

    RiderLocationService(RiderLocationStore locations, Clock clock) {
        this.locations = locations;
        this.clock = clock;
    }

    public void report(List<RiderLocation> reported) {
        locations.saveAll(reported, clock.instant());
    }

    /** Returns nothing when the rider is offline. */
    public Optional<GeoPoint> locate(UUID riderId) {
        return locations.find(riderId, onlineSince());
    }

    public List<UUID> findNearestOnline(GeoPoint center, double radiusMeters) {
        return locations.findNearest(center, radiusMeters, onlineSince());
    }

    /** Searches already skip silent riders. This keeps Redis from filling up with them. */
    @Scheduled(fixedDelayString = "PT5S")
    void removeOfflineRiders() {
        locations.removeNotSeenSince(onlineSince());
    }

    private Instant onlineSince() {
        return clock.instant().minus(SILENCE_LIMIT);
    }
}
