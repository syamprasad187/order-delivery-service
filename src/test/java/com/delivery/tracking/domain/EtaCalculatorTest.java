package com.delivery.tracking.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.delivery.order.domain.Order;
import com.delivery.order.domain.OrderItem;
import com.delivery.order.domain.OrderStatus;
import com.delivery.shared.geo.GeoPoint;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class EtaCalculatorTest {

    private static final GeoPoint RESTAURANT = new GeoPoint(17.44, 78.35);
    private static final GeoPoint HALFWAY = new GeoPoint(17.47, 78.35);
    private static final GeoPoint CUSTOMER = new GeoPoint(17.50, 78.35);

    @Test
    void estimateShrinksAsTheOrderProgresses() {
        assertThat(List.of(
                        remaining(OrderStatus.PLACED, CUSTOMER, null, 0),
                        remaining(OrderStatus.ACCEPTED, CUSTOMER, null, 5),
                        remaining(OrderStatus.READY, CUSTOMER, RESTAURANT, 15),
                        remaining(OrderStatus.PICKED_UP, CUSTOMER, HALFWAY, 20),
                        remaining(OrderStatus.PICKED_UP, CUSTOMER, CUSTOMER, 25)))
                .isSortedAccordingTo((earlier, later) -> later.compareTo(earlier))
                .doesNotHaveDuplicates()
                .endsWith(Duration.ofMinutes(1));
    }

    @Test
    void distanceDecidesTheTravelTime() {
        // 3.34 km in a straight line is 4.34 km by road, which takes 10.4 minutes at 25 km/h.
        assertThat(remaining(OrderStatus.PICKED_UP, CUSTOMER, HALFWAY, 20))
                .isBetween(Duration.ofMinutes(10), Duration.ofMinutes(11));
    }

    @Test
    void estimateStillShrinksWithoutADeliveryLocation() {
        assertThat(remaining(OrderStatus.PICKED_UP, null, new GeoPoint(17.45, 78.35), 20))
                .isLessThan(remaining(OrderStatus.PICKED_UP, null, RESTAURANT, 20));
    }

    private static Duration remaining(OrderStatus status, GeoPoint customer, GeoPoint rider, int minutesSincePaid) {
        Order order = new Order(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), status,
                List.of(new OrderItem("Biryani", 1, BigDecimal.TEN)), customer, Instant.EPOCH, Instant.EPOCH);
        return EtaCalculator.remaining(
                order, RESTAURANT, rider, Instant.EPOCH.plus(Duration.ofMinutes(minutesSincePaid)));
    }
}
