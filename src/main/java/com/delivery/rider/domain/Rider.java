package com.delivery.rider.domain;

import java.util.UUID;

/** Capacity is the number of orders the rider can carry at the same time. */
public record Rider(UUID id, int capacity) {

    public static final int DEFAULT_CAPACITY = 2;
}
