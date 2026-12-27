package com.delivery.tracking.domain;

import com.delivery.order.domain.Order;
import com.delivery.shared.geo.GeoPoint;
import java.time.Duration;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** Estimates the time until delivery from the remaining preparation and the remaining distance. */
public final class EtaCalculator {

    public static final Duration PREPARATION = Duration.ofMinutes(15);
    private static final Duration SHORTEST = Duration.ofMinutes(1);
    private static final double METERS_PER_SECOND = 25 / 3.6;
    /** Roads are longer than the straight line that the coordinates give. */
    private static final double ROAD_FACTOR = 1.3;
    private static final double TYPICAL_PICKUP_METERS = 2000;
    private static final double TYPICAL_DELIVERY_METERS = 3000;

    private EtaCalculator() {
    }

    /** Uses typical distances where the rider or the delivery location is unknown. */
    public static Duration remaining(Order order, GeoPoint restaurant, @Nullable GeoPoint rider, Instant now) {
        Duration remaining = switch (order.status()) {
            case PLACED -> PREPARATION
                    .plus(travelTime(TYPICAL_PICKUP_METERS))
                    .plus(deliveryTime(order, restaurant));
            case ACCEPTED -> remainingPreparation(order, now)
                    .plus(travelTime(TYPICAL_PICKUP_METERS))
                    .plus(deliveryTime(order, restaurant));
            case READY -> travelTime(rider == null ? TYPICAL_PICKUP_METERS : rider.metersTo(restaurant))
                    .plus(deliveryTime(order, restaurant));
            case PICKED_UP -> travelTime(distanceLeft(order, restaurant, rider));
            case DELIVERED, CANCELLED -> throw new IllegalArgumentException("Order " + order.id() + " has ended");
        };
        return remaining.compareTo(SHORTEST) < 0 ? SHORTEST : remaining;
    }

    /** The time from the restaurant to the customer. */
    public static Duration deliveryTime(Order order, GeoPoint restaurant) {
        return travelTime(deliveryDistance(order, restaurant));
    }

    private static Duration remainingPreparation(Order order, Instant now) {
        Duration left = PREPARATION.minus(Duration.between(order.paidAt(), now));
        return left.isNegative() ? Duration.ZERO : left;
    }

    private static double deliveryDistance(Order order, GeoPoint restaurant) {
        return order.deliveryLocation() == null
                ? TYPICAL_DELIVERY_METERS
                : restaurant.metersTo(order.deliveryLocation());
    }

    private static double distanceLeft(Order order, GeoPoint restaurant, @Nullable GeoPoint rider) {
        if (rider == null) {
            return deliveryDistance(order, restaurant);
        }
        return order.deliveryLocation() == null
                ? TYPICAL_DELIVERY_METERS - restaurant.metersTo(rider)
                : rider.metersTo(order.deliveryLocation());
    }

    private static Duration travelTime(double meters) {
        return Duration.ofSeconds(Math.round(meters * ROAD_FACTOR / METERS_PER_SECOND));
    }
}
