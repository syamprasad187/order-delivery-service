package com.delivery.rider.domain;

import java.util.UUID;

/** Published on every server when a rider reports a position to any of them. */
public record RiderMoved(UUID riderId) {
}
