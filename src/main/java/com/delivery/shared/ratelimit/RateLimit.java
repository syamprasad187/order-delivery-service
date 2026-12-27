package com.delivery.shared.ratelimit;

import java.time.Duration;

/** How often one subject, such as a user, may do something within a period. */
public record RateLimit(String name, int maximum, Duration period) {
}
