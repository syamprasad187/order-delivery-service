package com.delivery.support.application;

import com.delivery.order.application.OrderErrors;
import com.delivery.order.application.OrderService;
import com.delivery.order.domain.Order;
import com.delivery.shared.security.AuthenticatedUser;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * The tools offered to the assistant for one question. They only read, and only orders the asking user may see, so a
 * manipulated question cannot reach anything else. The last report is kept as the factual part of the response.
 */
public final class OrderLookup {

    private static final int RECENT_ORDERS = 5;

    private final AuthenticatedUser user;
    private final @Nullable UUID requestedOrder;
    private final OrderService orderService;
    private final OrderReportService reportService;
    private @Nullable OrderReport lastReport;
    private boolean declined;

    OrderLookup(
            AuthenticatedUser user,
            @Nullable UUID requestedOrder,
            OrderService orderService,
            OrderReportService reportService) {
        this.user = user;
        this.requestedOrder = requestedOrder;
        this.orderService = orderService;
        this.reportService = reportService;
    }

    /** Lists the user's latest orders, newest first. */
    public List<RecentOrder> recentOrders() {
        return orderService.findRecent(user.id(), RECENT_ORDERS).stream().map(RecentOrder::from).toList();
    }

    /** A question about one order can only be answered with that order. */
    public OrderReport orderReport(UUID orderId) {
        if (requestedOrder != null && !requestedOrder.equals(orderId)) {
            throw OrderErrors.orderNotFound();
        }
        lastReport = reportService.describe(orderService.get(orderId, user));
        return lastReport;
    }

    /** Marks the question as unrelated to orders. */
    public void decline() {
        declined = true;
    }

    boolean isDeclined() {
        return declined;
    }

    Optional<OrderReport> lastReport() {
        return Optional.ofNullable(lastReport);
    }

    public record RecentOrder(UUID orderId, String status, String placedAt) {

        private static RecentOrder from(Order order) {
            return new RecentOrder(order.id(), order.status().name(), order.createdAt().toString());
        }
    }
}
