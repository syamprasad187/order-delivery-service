package com.delivery.shared.geo;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

/** A position on the map. Latitude is limited to the range that Redis GEO can store. */
public record GeoPoint(
        @NotNull @DecimalMin("-85.05") @DecimalMax("85.05") Double lat,
        @NotNull @DecimalMin("-180") @DecimalMax("180") Double lng) {

    private static final double EARTH_RADIUS_METERS = 6_371_000;

    /** Straight-line distance, using the haversine formula. */
    public double metersTo(GeoPoint other) {
        double latChange = Math.toRadians(other.lat - lat);
        double lngChange = Math.toRadians(other.lng - lng);
        double chord = Math.pow(Math.sin(latChange / 2), 2)
                + Math.cos(Math.toRadians(lat)) * Math.cos(Math.toRadians(other.lat))
                * Math.pow(Math.sin(lngChange / 2), 2);
        return 2 * EARTH_RADIUS_METERS * Math.asin(Math.sqrt(chord));
    }
}
