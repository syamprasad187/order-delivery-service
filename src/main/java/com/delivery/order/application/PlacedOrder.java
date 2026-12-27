package com.delivery.order.application;

import com.delivery.order.domain.Order;

/** {@code created} is false when a repeated request returned the original order. */
public record PlacedOrder(Order order, boolean created) {
}
