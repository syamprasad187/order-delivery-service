package com.delivery.order.domain;

import com.delivery.shared.security.Role;
import java.util.Set;

public enum OrderStatus {
    PLACED,
    ACCEPTED,
    READY,
    PICKED_UP,
    DELIVERED,
    CANCELLED;

    public boolean canChangeTo(OrderStatus target) {
        return switch (this) {
            case PLACED -> target == ACCEPTED || target == CANCELLED;
            case ACCEPTED -> target == READY || target == CANCELLED;
            case READY -> target == PICKED_UP || target == CANCELLED;
            case PICKED_UP -> target == DELIVERED;
            case DELIVERED, CANCELLED -> false;
        };
    }

    public boolean isFinal() {
        return this == DELIVERED || this == CANCELLED;
    }

    /** The roles that may move an order into this status. */
    Set<Role> requestableBy() {
        return switch (this) {
            case PLACED -> Set.of();
            case ACCEPTED, READY -> Set.of(Role.RESTAURANT, Role.ADMIN);
            case PICKED_UP, DELIVERED -> Set.of(Role.RIDER);
            case CANCELLED -> Set.of(Role.CUSTOMER, Role.RESTAURANT, Role.ADMIN);
        };
    }
}
