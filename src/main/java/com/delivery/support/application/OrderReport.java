package com.delivery.support.application;

import com.delivery.order.domain.OrderStatus;
import com.delivery.support.domain.DelayReason;
import com.delivery.support.domain.OrderProgress;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Everything the assistant may say about an order. It holds no names, addresses or phone numbers. */
public record OrderReport(
        UUID orderId,
        OrderStatus status,
        String summary,
        boolean delayed,
        List<DelayReason> delayReasons,
        @Nullable Long etaMinutes,
        Instant placedAt,
        OrderProgress progress) {
}
