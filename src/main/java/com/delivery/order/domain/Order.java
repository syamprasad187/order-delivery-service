package com.delivery.order.domain;

import com.delivery.shared.error.ApplicationException;
import com.delivery.shared.error.ErrorCategory;
import com.delivery.shared.geo.GeoPoint;
import com.delivery.shared.security.AuthenticatedUser;
import com.delivery.shared.security.Role;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record Order(
        UUID id,
        UUID customerId,
        UUID restaurantId,
        @Nullable UUID riderId,
        OrderStatus status,
        List<OrderItem> items,
        @Nullable GeoPoint deliveryLocation,
        @Nullable Instant paidAt,
        Instant createdAt) {

    public static Order place(
            UUID customerId,
            UUID restaurantId,
            List<OrderItem> items,
            @Nullable GeoPoint deliveryLocation,
            Instant now) {
        return new Order(
                UUID.randomUUID(), customerId, restaurantId, null, OrderStatus.PLACED, items, deliveryLocation, null, now);
    }

    public BigDecimal total() {
        return items.stream().map(OrderItem::total).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public PaymentStatus paymentStatus() {
        if (paidAt == null) {
            return PaymentStatus.PENDING;
        }
        return status == OrderStatus.CANCELLED ? PaymentStatus.REFUND_DUE : PaymentStatus.PAID;
    }

    public boolean requestsTheSameAs(Order other) {
        return restaurantId.equals(other.restaurantId)
                && items.equals(other.items)
                && Objects.equals(deliveryLocation, other.deliveryLocation);
    }

    public boolean isVisibleTo(AuthenticatedUser user) {
        return switch (user.role()) {
            case CUSTOMER -> user.id().equals(customerId);
            case RESTAURANT -> user.id().equals(restaurantId);
            case RIDER -> user.id().equals(riderId);
            case ADMIN -> true;
        };
    }

    public boolean isWaitingForRider() {
        return status == OrderStatus.READY && riderId == null;
    }

    public Order assignedTo(UUID rider) {
        if (!isWaitingForRider()) {
            throw new IllegalStateException("Order " + id + " is not waiting for a rider");
        }
        return new Order(id, customerId, restaurantId, rider, status, items, deliveryLocation, paidAt, createdAt);
    }

    public Order paid(Instant now) {
        return new Order(id, customerId, restaurantId, riderId, status, items, deliveryLocation, now, createdAt);
    }

    /** Applies a change requested by a user. Asking again for the current status changes nothing. */
    public Order changeStatus(OrderStatus target, AuthenticatedUser user) {
        if (target != status) {
            requireLegalChange(target);
        }
        if (!target.requestableBy().contains(user.role())) {
            throw new ApplicationException(
                    ErrorCategory.FORBIDDEN, "FORBIDDEN", "Your role cannot set the status " + target);
        }
        if (target == OrderStatus.CANCELLED && status == OrderStatus.READY && user.role() == Role.CUSTOMER) {
            throw new ApplicationException(
                    ErrorCategory.CONFLICT, "CANCELLATION_TOO_LATE", "The food is ready, so the order cannot be cancelled");
        }
        return target == status ? this : withStatus(target);
    }

    /** Applies a change made by the system itself. */
    public Order changeStatus(OrderStatus target) {
        requireLegalChange(target);
        return withStatus(target);
    }

    private void requireLegalChange(OrderStatus target) {
        if (!status.canChangeTo(target)) {
            throw new ApplicationException(
                    ErrorCategory.CONFLICT, "ILLEGAL_TRANSITION", "An order cannot go from " + status + " to " + target);
        }
        if (target == OrderStatus.ACCEPTED && paidAt == null) {
            throw new ApplicationException(
                    ErrorCategory.CONFLICT, "PAYMENT_REQUIRED", "The order can be accepted only after payment succeeds");
        }
    }

    private Order withStatus(OrderStatus target) {
        return new Order(id, customerId, restaurantId, riderId, target, items, deliveryLocation, paidAt, createdAt);
    }
}
