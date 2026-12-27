package com.delivery.evaluation;

import com.delivery.shared.geo.GeoPoint;
import java.util.concurrent.ThreadLocalRandom;

/** Picks random points around a centre, spread evenly over the area. */
final class NearbyPoints {

    private static final double METERS_PER_DEGREE = 111_320;

    private NearbyPoints() {
    }

    static GeoPoint within(double radiusMeters, GeoPoint center) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        double distance = radiusMeters * Math.sqrt(random.nextDouble());
        double bearing = random.nextDouble(2 * Math.PI);
        double lat = center.lat() + distance * Math.cos(bearing) / METERS_PER_DEGREE;
        double lng = center.lng()
                + distance * Math.sin(bearing) / (METERS_PER_DEGREE * Math.cos(Math.toRadians(center.lat())));
        return new GeoPoint(Math.clamp(lat, -85.05, 85.05), Math.clamp(lng, -180.0, 180.0));
    }
}
