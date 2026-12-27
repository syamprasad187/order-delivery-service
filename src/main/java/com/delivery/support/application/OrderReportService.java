package com.delivery.support.application;

import com.delivery.order.domain.Order;
import com.delivery.order.domain.OrderRepository;
import com.delivery.order.domain.OrderStatus;
import com.delivery.support.domain.DelayClassifier;
import com.delivery.support.domain.DelayReason;
import com.delivery.support.domain.OrderProgress;
import com.delivery.support.domain.OrderProgressRepository;
import com.delivery.tracking.application.TrackingService;
import com.delivery.tracking.application.TrackingUpdate;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/** Describes where an order is and why it is late, using only recorded facts. */
@Service
public class OrderReportService {

    private static final int MAX_ORDERS_IN_PROGRESS = 100;

    private final OrderRepository orders;
    private final OrderProgressRepository progressRepository;
    private final TrackingService trackingService;
    private final Clock clock;

    OrderReportService(
            OrderRepository orders,
            OrderProgressRepository progressRepository,
            TrackingService trackingService,
            Clock clock) {
        this.orders = orders;
        this.progressRepository = progressRepository;
        this.trackingService = trackingService;
        this.clock = clock;
    }

    public OrderReport describe(Order order) {
        OrderProgress progress = progressRepository.find(order.id());
        TrackingUpdate tracking = trackingService.currentState(order);
        List<DelayReason> reasons = DelayClassifier.classify(
                order,
                progress,
                trackingService.deliveryTime(order),
                tracking.riderLocation() != null,
                clock.instant());
        Long etaMinutes = tracking.etaSeconds() == null ? null : Math.ceilDiv(tracking.etaSeconds(), 60L);
        return new OrderReport(
                order.id(), order.status(), summarize(order, etaMinutes, reasons), !reasons.isEmpty(), reasons,
                etaMinutes, order.createdAt(), progress);
    }

    /** Lists the late orders among the oldest ones in progress. */
    public List<OrderReport> findDelayed() {
        return orders.findOldestInProgressIds(MAX_ORDERS_IN_PROGRESS).stream()
                .map(this::describeById)
                .filter(OrderReport::delayed)
                .toList();
    }

    private OrderReport describeById(UUID orderId) {
        return describe(orders.findById(orderId).orElseThrow());
    }

    private static String summarize(Order order, @Nullable Long etaMinutes, List<DelayReason> reasons) {
        StringBuilder summary = new StringBuilder(switch (order.status()) {
            case PLACED -> "The order is waiting for payment.";
            case ACCEPTED -> "The restaurant is preparing the order.";
            case READY -> order.isWaitingForRider()
                    ? "The food is ready and we are looking for a rider."
                    : "The food is ready and a rider is on the way to the restaurant.";
            case PICKED_UP -> "The rider has picked up the order and is on the way to the customer.";
            case DELIVERED -> "The order has been delivered.";
            case CANCELLED -> "The order was cancelled.";
        });
        if (etaMinutes != null) {
            summary.append(" It should arrive in about ").append(etaMinutes)
                    .append(order.status() == OrderStatus.PLACED ? " minutes after payment." : " minutes.");
        }
        if (!reasons.isEmpty()) {
            summary.append(order.status().isFinal() ? " It was late because " : " It is late because ")
                    .append(reasons.stream().map(DelayReason::description).collect(Collectors.joining(", and ")))
                    .append('.');
        }
        return summary.toString();
    }
}
