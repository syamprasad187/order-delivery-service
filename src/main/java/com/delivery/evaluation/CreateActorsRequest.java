package com.delivery.evaluation;

import com.delivery.rider.domain.Rider;
import com.delivery.shared.geo.GeoPoint;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

record CreateActorsRequest(
        @Nullable @Min(0) @Max(MAX_PER_ROLE) Integer riders,
        @Nullable @Min(0) @Max(MAX_PER_ROLE) Integer restaurants,
        @Nullable @Min(0) @Max(MAX_PER_ROLE) Integer customers,
        @NotNull @Valid GeoPoint near,
        @Nullable @Min(1) @Max(10) Integer riderCapacity) {

    private static final int MAX_PER_ROLE = 1000;

    CreateActorsRequest {
        riders = Objects.requireNonNullElse(riders, 0);
        restaurants = Objects.requireNonNullElse(restaurants, 0);
        customers = Objects.requireNonNullElse(customers, 0);
        riderCapacity = Objects.requireNonNullElse(riderCapacity, Rider.DEFAULT_CAPACITY);
    }
}
