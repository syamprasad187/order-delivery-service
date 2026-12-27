package com.delivery.order.domain;

/** Published inside the transaction that changes the order, so listeners succeed or fail together with it. */
public record OrderStatusChanged(Order order) {
}
