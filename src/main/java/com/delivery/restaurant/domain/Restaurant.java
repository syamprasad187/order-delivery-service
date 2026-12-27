package com.delivery.restaurant.domain;

import com.delivery.shared.geo.GeoPoint;
import java.util.UUID;

public record Restaurant(UUID id, GeoPoint location) {
}
