package com.delivery.order.web;

import com.delivery.order.domain.Order;
import com.delivery.order.domain.OrderItem;
import com.delivery.order.domain.OrderStatus;
import com.delivery.order.domain.PaymentStatus;
import com.delivery.shared.geo.GeoPoint;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record OrderResponse(
        UUID id,
        OrderStatus status,
        BigDecimal total,
        PaymentStatus paymentStatus,
        UUID customerId,
        UUID restaurantId,
        @Nullable UUID riderId,
        List<OrderItem> items,
        @Nullable GeoPoint deliveryLocation,
        Instant createdAt) {

    static OrderResponse from(Order order) {
        return new OrderResponse(
                order.id(),
                order.status(),
                order.total(),
                order.paymentStatus(),
                order.customerId(),
                order.restaurantId(),
                order.riderId(),
                order.items(),
                order.deliveryLocation(),
                order.createdAt());
    }
}
