package com.delivery.support.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.delivery.order.domain.Order;
import com.delivery.order.domain.OrderItem;
import com.delivery.order.domain.OrderStatus;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DelayClassifierTest {

    private static final Duration DELIVERY_TIME = Duration.ofMinutes(10);

    @Test
    void orderWithinEveryLimitIsNotLate() {
        assertThat(classify(OrderStatus.PICKED_UP, true, new OrderProgress(
                minute(0), minute(14), minute(15), minute(20), null, false, 1), true, 30)).isEmpty();
    }

    @Test
    void everyLateStepIsReported() {
        assertThat(classify(OrderStatus.PLACED, false, new OrderProgress(
                null, null, null, null, null, false, 0), false, 6))
                .containsExactly(DelayReason.AWAITING_PAYMENT);
        assertThat(classify(OrderStatus.READY, false, new OrderProgress(
                minute(0), minute(20), null, null, null, false, 0), false, 22))
                .containsExactly(DelayReason.RESTAURANT_SLOW, DelayReason.NO_RIDER_AVAILABLE);
        assertThat(classify(OrderStatus.READY, false, new OrderProgress(
                minute(0), minute(5), null, null, null, true, 2), false, 7))
                .containsExactly(DelayReason.RIDERS_NOT_ACCEPTING);
        assertThat(classify(OrderStatus.READY, false, new OrderProgress(
                minute(0), minute(5), null, null, null, false, 1), false, 45))
                .containsExactly(DelayReason.NO_RIDER_AVAILABLE);
        assertThat(classify(OrderStatus.READY, true, new OrderProgress(
                minute(0), minute(5), minute(40), null, null, false, 3), true, 41))
                .containsExactly(DelayReason.RIDERS_NOT_ACCEPTING);
        assertThat(classify(OrderStatus.READY, true, new OrderProgress(
                minute(0), minute(5), minute(6), null, null, false, 0), false, 30))
                .containsExactly(DelayReason.RIDER_SLOW_TO_PICK_UP, DelayReason.RIDER_OFFLINE);
        assertThat(classify(OrderStatus.DELIVERED, true, new OrderProgress(
                minute(0), minute(5), minute(6), minute(10), minute(40), false, 0), false, 500))
                .containsExactly(DelayReason.DELIVERY_SLOW);
    }

    private static List<DelayReason> classify(
            OrderStatus status, boolean hasRider, OrderProgress progress, boolean riderOnline, int minutesNow) {
        Order order = new Order(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), hasRider ? UUID.randomUUID() : null, status,
                List.of(new OrderItem("Biryani", 1, BigDecimal.TEN)), null, progress.acceptedAt(), minute(0));
        return DelayClassifier.classify(order, progress, DELIVERY_TIME, riderOnline, minute(minutesNow));
    }

    private static Instant minute(int minutes) {
        return Instant.EPOCH.plus(Duration.ofMinutes(minutes));
    }
}
