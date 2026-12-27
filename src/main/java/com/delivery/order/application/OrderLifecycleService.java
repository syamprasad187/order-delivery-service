package com.delivery.order.application;

import com.delivery.order.domain.Order;
import com.delivery.order.domain.OrderRepository;
import com.delivery.order.domain.OrderStatus;
import com.delivery.order.domain.OrderStatusChanged;
import com.delivery.shared.error.ApplicationException;
import com.delivery.shared.error.ErrorCategory;
import com.delivery.shared.security.AuthenticatedUser;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Moves orders through their lifecycle. Every change locks the order first, so changes never overlap. */
@Service
public class OrderLifecycleService {

    private static final Logger log = LoggerFactory.getLogger(OrderLifecycleService.class);

    private final OrderRepository orders;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    OrderLifecycleService(OrderRepository orders, ApplicationEventPublisher events, Clock clock) {
        this.orders = orders;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public Order changeStatus(UUID orderId, OrderStatus target, AuthenticatedUser user) {
        Order order = lock(orderId);
        if (!order.isVisibleTo(user)) {
            throw OrderErrors.notYourOrder();
        }
        return save(order, order.changeStatus(target, user), user.id());
    }

    /** Accepts a waiting order. An order that was cancelled meanwhile stays cancelled and becomes due for a refund. */
    @Transactional
    public Order confirmPayment(UUID orderId, BigDecimal amount) {
        Order order = lock(orderId);
        if (order.total().compareTo(amount) != 0) {
            throw new ApplicationException(
                    ErrorCategory.INVALID, "AMOUNT_MISMATCH", "The amount does not match the order total");
        }
        if (order.paidAt() != null) {
            log.warn("Order {} was paid more than once, so {} has to be refunded", orderId, amount);
            return order;
        }
        Order paid = order.paid(clock.instant());
        return save(order, paid.status() == OrderStatus.PLACED ? paid.changeStatus(OrderStatus.ACCEPTED) : paid, null);
    }

    private Order lock(UUID orderId) {
        return orders.findByIdForUpdate(orderId).orElseThrow(OrderErrors::orderNotFound);
    }

    private Order save(Order before, Order after, @Nullable UUID changedBy) {
        if (after.equals(before)) {
            return before;
        }
        orders.update(after);
        if (after.status() != before.status()) {
            orders.recordStatus(after, changedBy, clock.instant());
            events.publishEvent(new OrderStatusChanged(after));
        }
        return after;
    }
}
