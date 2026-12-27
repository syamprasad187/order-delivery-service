package com.delivery.rider.domain;

import java.util.UUID;

/** Capacity is the number of orders the rider can carry. Pending offers use a slot as well. */
public record Rider(UUID id, int capacity, int slotsInUse) {

    public static final int DEFAULT_CAPACITY = 2;

    public static Rider withCapacity(UUID id, int capacity) {
        return new Rider(id, capacity, 0);
    }
}
