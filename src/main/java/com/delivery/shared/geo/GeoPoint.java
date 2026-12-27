package com.delivery.shared.geo;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

/** A position on the map. Latitude is limited to the range that Redis GEO can store. */
public record GeoPoint(
        @NotNull @DecimalMin("-85.05") @DecimalMax("85.05") Double lat,
        @NotNull @DecimalMin("-180") @DecimalMax("180") Double lng) {
}
