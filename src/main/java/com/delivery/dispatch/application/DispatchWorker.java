package com.delivery.dispatch.application;

import com.delivery.dispatch.domain.DispatchQueue;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Works through the dispatch queue in the background. Several servers can do this at the same time. */
@Component
class DispatchWorker {

    private static final Logger log = LoggerFactory.getLogger(DispatchWorker.class);
    private static final Duration CLAIM_TIME = Duration.ofSeconds(5);
    private static final int MAX_ORDERS_PER_RUN = 100;

    private final DispatchQueue queue;
    private final OrderDispatcher dispatcher;

    DispatchWorker(DispatchQueue queue, OrderDispatcher dispatcher) {
        this.queue = queue;
        this.dispatcher = dispatcher;
    }

    /** Each run is limited, because a long backlog would otherwise hold up the other scheduled tasks. */
    @Scheduled(fixedDelayString = "PT0.25S")
    void dispatchDueOrders() {
        for (int handled = 0; handled < MAX_ORDERS_PER_RUN; handled++) {
            Optional<UUID> next = queue.claimNext(CLAIM_TIME);
            if (next.isEmpty()) {
                return;
            }
            dispatch(next.get());
        }
    }

    /** A failing order is retried once its claim ends, and does not hold up the others. */
    private void dispatch(UUID orderId) {
        try {
            dispatcher.dispatch(orderId);
        } catch (RuntimeException exception) {
            log.error("Dispatching order {} failed and will be retried", orderId, exception);
        }
    }
}
