package com.delivery.dispatch.application;

import com.delivery.dispatch.domain.DispatchQueue;
import com.delivery.dispatch.domain.Offer;
import com.delivery.dispatch.domain.OfferRepository;
import com.delivery.dispatch.domain.OfferStatus;
import com.delivery.order.domain.Order;
import com.delivery.order.domain.OrderRepository;
import com.delivery.order.domain.RiderAssigned;
import com.delivery.shared.error.ApplicationException;
import com.delivery.shared.error.ErrorCategory;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Lets riders see and accept the orders offered to them. */
@Service
public class OfferService {

    private final OfferRepository offers;
    private final OrderRepository orders;
    private final DispatchQueue queue;
    private final ApplicationEventPublisher events;

    OfferService(
            OfferRepository offers, OrderRepository orders, DispatchQueue queue, ApplicationEventPublisher events) {
        this.offers = offers;
        this.orders = orders;
        this.queue = queue;
        this.events = events;
    }

    public List<Offer> findOpen(UUID riderId) {
        return offers.findOpen(riderId);
    }

    /** Accepting twice is harmless. The slot reserved for the offer simply stays in use for the order. */
    @Transactional
    public Offer accept(UUID riderId, UUID offerId) {
        UUID orderId = find(riderId, offerId).orderId();
        Order order = orders.findByIdForUpdate(orderId).orElseThrow();
        // Read again, because the offer may have changed while this request waited for the lock.
        Offer offer = find(riderId, offerId);
        return switch (offer.status()) {
            case ACCEPTED -> offer;
            case EXPIRED -> throw expired();
            case CANCELLED -> throw new ApplicationException(
                    ErrorCategory.CONFLICT, "OFFER_CANCELLED", "The order was cancelled");
            case PENDING -> {
                if (offer.timedOut()) {
                    throw expired();
                }
                offers.updateStatus(offerId, OfferStatus.ACCEPTED);
                Order assigned = order.assignedTo(riderId);
                orders.update(assigned);
                queue.remove(orderId);
                events.publishEvent(new RiderAssigned(assigned));
                yield offer;
            }
        };
    }

    private Offer find(UUID riderId, UUID offerId) {
        return offers.findById(offerId)
                .filter(offer -> offer.riderId().equals(riderId))
                .orElseThrow(() -> new ApplicationException(
                        ErrorCategory.NOT_FOUND, "OFFER_NOT_FOUND", "The offer does not exist"));
    }

    private static ApplicationException expired() {
        return new ApplicationException(
                ErrorCategory.CONFLICT, "OFFER_EXPIRED", "The offer was not accepted in time");
    }
}
