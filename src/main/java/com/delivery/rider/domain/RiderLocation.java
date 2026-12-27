package com.delivery.rider.domain;

import com.delivery.shared.geo.GeoPoint;
import java.util.UUID;

public record RiderLocation(UUID riderId, GeoPoint point) {
}
