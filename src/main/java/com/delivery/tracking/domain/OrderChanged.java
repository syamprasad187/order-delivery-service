package com.delivery.tracking.domain;

import java.util.UUID;

/** Published on every server when an order changes on any of them. */
public record OrderChanged(UUID orderId) {
}
