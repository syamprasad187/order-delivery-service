package com.delivery.rider.web;

import com.delivery.rider.domain.Rider;
import com.delivery.shared.geo.GeoPoint;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record RiderResponse(UUID id, int capacity, int slotsInUse, boolean online, @Nullable GeoPoint location) {

    static RiderResponse of(Rider rider, @Nullable GeoPoint location) {
        return new RiderResponse(rider.id(), rider.capacity(), rider.slotsInUse(), location != null, location);
    }
}
