package com.delivery.dispatch.application;

import com.delivery.dispatch.domain.DispatchQueue;
import com.delivery.dispatch.domain.OfferRepository;
import com.delivery.dispatch.domain.OfferStatus;
import com.delivery.order.domain.Order;
import com.delivery.order.domain.OrderStatusChanged;
import com.delivery.rider.domain.RiderRepository;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Starts dispatch when food is ready, and frees the rider when an order ends. */
@Component
class OrderStatusListener {

    private final DispatchQueue queue;
    private final OfferRepository offers;
    private final RiderRepository riders;

    OrderStatusListener(DispatchQueue queue, OfferRepository offers, RiderRepository riders) {
        this.queue = queue;
        this.offers = offers;
        this.riders = riders;
    }

    @EventListener
    void onStatusChanged(OrderStatusChanged event) {
        Order order = event.order();
        switch (order.status()) {
            case READY -> queue.add(order.id());
            case DELIVERED -> riders.releaseSlot(order.riderId());
            case CANCELLED -> cancelDispatch(order);
            case PLACED, ACCEPTED, PICKED_UP -> { }
        }
    }

    private void cancelDispatch(Order order) {
        queue.remove(order.id());
        offers.findLive(order.id()).ifPresent(offer -> {
            offers.updateStatus(offer.id(), OfferStatus.CANCELLED);
            riders.releaseSlot(offer.riderId());
        });
    }
}
