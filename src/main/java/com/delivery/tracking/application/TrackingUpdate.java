package com.delivery.tracking.application;

import com.delivery.order.domain.OrderStatus;
import com.delivery.shared.geo.GeoPoint;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Everything a customer sees while waiting. The estimate is missing once the order has ended. */
public record TrackingUpdate(
        UUID orderId,
        OrderStatus status,
        @Nullable UUID riderId,
        @Nullable GeoPoint riderLocation,
        @Nullable Long etaSeconds,
        @Nullable Instant estimatedDeliveryAt,
        Instant updatedAt) {
}
