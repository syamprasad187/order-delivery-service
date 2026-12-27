package com.delivery.support.application;

import com.delivery.order.application.OrderService;
import com.delivery.shared.ratelimit.RateLimit;
import com.delivery.shared.ratelimit.RateLimiter;
import com.delivery.shared.security.AuthenticatedUser;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/** Answers questions about orders. */
@Service
public class SupportService {

    /** Keeps one user from spending the AI quota of everyone. */
    private static final RateLimit QUESTIONS = new RateLimit("support-questions", 20, Duration.ofMinutes(1));

    private final SupportAssistant assistant;
    private final OrderService orderService;
    private final OrderReportService reportService;
    private final RateLimiter rateLimiter;

    SupportService(
            SupportAssistant assistant,
            OrderService orderService,
            OrderReportService reportService,
            RateLimiter rateLimiter) {
        this.assistant = assistant;
        this.orderService = orderService;
        this.reportService = reportService;
        this.rateLimiter = rateLimiter;
    }

    /** Uses the assistant's words only when it looked at an order. Otherwise the facts are given directly. */
    public SupportAnswer ask(AuthenticatedUser user, String question, @Nullable UUID orderId) {
        rateLimiter.use(QUESTIONS, user.id().toString());
        if (orderId != null) {
            orderService.get(orderId, user);
        }
        OrderLookup lookup = new OrderLookup(user, orderId, orderService, reportService);
        Optional<String> answer = assistant.answer(question, orderId, lookup);
        if (lookup.isDeclined()) {
            return new SupportAnswer("I can only help with questions about your orders.", true, null);
        }
        return lookup.lastReport()
                .flatMap(report -> answer.map(text -> new SupportAnswer(text, true, report)))
                .orElseGet(() -> answerDirectly(orderId, lookup));
    }

    private static SupportAnswer answerDirectly(@Nullable UUID orderId, OrderLookup lookup) {
        return Optional.ofNullable(orderId)
                .or(() -> lookup.recentOrders().stream().findFirst().map(OrderLookup.RecentOrder::orderId))
                .map(lookup::orderReport)
                .map(report -> new SupportAnswer(report.summary(), false, report))
                .orElseGet(() -> new SupportAnswer("I could not find an order of yours.", false, null));
    }
}
