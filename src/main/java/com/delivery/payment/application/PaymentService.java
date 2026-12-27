package com.delivery.payment.application;

import com.delivery.order.application.OrderLifecycleService;
import com.delivery.payment.domain.PaymentEvent;
import com.delivery.payment.domain.PaymentEventRepository;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentService {

    private final OrderLifecycleService orderLifecycle;
    private final PaymentEventRepository events;
    private final Clock clock;

    PaymentService(OrderLifecycleService orderLifecycle, PaymentEventRepository events, Clock clock) {
        this.orderLifecycle = orderLifecycle;
        this.events = events;
        this.clock = clock;
    }

    /**
     * Applies a payment once, however often the provider sends it. The event and the order change are saved
     * together, so a failed attempt leaves nothing behind and can be sent again.
     */
    @Transactional
    public void process(PaymentEvent event) {
        if (events.insertIfNew(event, clock.instant())) {
            orderLifecycle.confirmPayment(event.orderId(), event.amount());
        }
    }
}
