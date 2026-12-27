package com.delivery.order.application;

import com.delivery.order.domain.Order;
import com.delivery.order.domain.OrderRepository;
import com.delivery.restaurant.domain.RestaurantRepository;
import com.delivery.shared.error.ApplicationException;
import com.delivery.shared.error.ErrorCategory;
import com.delivery.shared.security.AuthenticatedUser;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Places orders and shows them to the people involved. */
@Service
public class OrderService {

    private final OrderRepository orders;
    private final RestaurantRepository restaurants;
    private final Clock clock;

    OrderService(OrderRepository orders, RestaurantRepository restaurants, Clock clock) {
        this.orders = orders;
        this.restaurants = restaurants;
        this.clock = clock;
    }

    @Transactional
    public PlacedOrder place(UUID customerId, String idempotencyKey, NewOrder request) {
        if (restaurants.findById(request.restaurantId()).isEmpty()) {
            throw new ApplicationException(
                    ErrorCategory.NOT_FOUND, "RESTAURANT_NOT_FOUND", "The restaurant does not exist");
        }
        // PostgreSQL stores microseconds, so the first response matches every later one.
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        Order order = Order.place(
                customerId, request.restaurantId(), request.items(), request.deliveryLocation(), now);
        if (orders.insertIfKeyIsUnused(order, idempotencyKey)) {
            orders.recordStatus(order, customerId, now);
            return new PlacedOrder(order, true);
        }
        Order original = orders.findByIdempotencyKey(customerId, idempotencyKey).orElseThrow();
        if (!original.requestsTheSameAs(order)) {
            throw new ApplicationException(
                    ErrorCategory.CONFLICT,
                    "IDEMPOTENCY_KEY_REUSED",
                    "This Idempotency-Key was already used for a different order");
        }
        return new PlacedOrder(original, false);
    }

    /** Lists a customer's latest orders, newest first. */
    @Transactional(readOnly = true)
    public List<Order> findRecent(UUID customerId, int limit) {
        return orders.findRecentIds(customerId, limit).stream()
                .map(id -> orders.findById(id).orElseThrow())
                .toList();
    }

    @Transactional(readOnly = true)
    public Order get(UUID orderId, AuthenticatedUser user) {
        Order order = orders.findById(orderId).orElseThrow(OrderErrors::orderNotFound);
        if (!order.isVisibleTo(user)) {
            throw OrderErrors.notYourOrder();
        }
        return order;
    }
}
