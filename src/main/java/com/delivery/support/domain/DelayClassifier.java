package com.delivery.support.domain;

import com.delivery.order.domain.Order;
import com.delivery.order.domain.OrderStatus;
import com.delivery.tracking.domain.EtaCalculator;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** Compares how long each step took with how long it should take. */
public final class DelayClassifier {

    private static final Duration PAYMENT_LIMIT = Duration.ofMinutes(5);
    private static final Duration RIDER_SEARCH_LIMIT = Duration.ofSeconds(30);
    private static final Duration ASSIGNMENT_LIMIT = Duration.ofMinutes(2);
    /** Covers a rider who starts at the edge of the search radius. */
    private static final Duration PICKUP_LIMIT = Duration.ofMinutes(20);
    private static final Duration DELIVERY_TOLERANCE = Duration.ofMinutes(5);

    private DelayClassifier() {
    }

    /** Returns the reasons in the order in which they happened. The list is empty when nothing is late. */
    public static List<DelayReason> classify(
            Order order, OrderProgress progress, Duration deliveryTime, boolean riderOnline, Instant now) {
        List<DelayReason> reasons = new ArrayList<>();
        if (order.status() == OrderStatus.CANCELLED) {
            return reasons;
        }
        if (order.status() == OrderStatus.PLACED && exceeds(PAYMENT_LIMIT, order.createdAt(), null, now)) {
            reasons.add(DelayReason.AWAITING_PAYMENT);
        }
        if (exceeds(EtaCalculator.PREPARATION, progress.acceptedAt(), progress.readyAt(), now)) {
            reasons.add(DelayReason.RESTAURANT_SLOW);
        }
        boolean searching = order.isWaitingForRider();
        Duration searchLimit = searching ? RIDER_SEARCH_LIMIT : ASSIGNMENT_LIMIT;
        if (exceeds(searchLimit, progress.readyAt(), progress.riderAssignedAt(), now)) {
            if (progress.missedOffers() > 0 && (progress.offerPending() || !searching)) {
                reasons.add(DelayReason.RIDERS_NOT_ACCEPTING);
            } else if (!progress.offerPending()) {
                reasons.add(DelayReason.NO_RIDER_AVAILABLE);
            }
        }
        if (exceeds(PICKUP_LIMIT, progress.riderAssignedAt(), progress.pickedUpAt(), now)) {
            reasons.add(DelayReason.RIDER_SLOW_TO_PICK_UP);
        }
        if (exceeds(deliveryTime.plus(DELIVERY_TOLERANCE), progress.pickedUpAt(), progress.deliveredAt(), now)) {
            reasons.add(DelayReason.DELIVERY_SLOW);
        }
        if (order.riderId() != null && !order.status().isFinal() && !riderOnline) {
            reasons.add(DelayReason.RIDER_OFFLINE);
        }
        return reasons;
    }

    /** A step that has not started cannot be late, and one that has not ended is measured until now. */
    private static boolean exceeds(Duration limit, @Nullable Instant start, @Nullable Instant end, Instant now) {
        return start != null && Duration.between(start, end == null ? now : end).compareTo(limit) > 0;
    }
}
