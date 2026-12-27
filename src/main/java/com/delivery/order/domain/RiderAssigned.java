package com.delivery.order.domain;

/** Published inside the transaction in which a rider takes the order. */
public record RiderAssigned(Order order) {
}
