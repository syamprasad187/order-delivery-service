package com.delivery.dispatch.application;

import com.delivery.dispatch.domain.DispatchQueue;
import com.delivery.dispatch.domain.Offer;
import com.delivery.dispatch.domain.OfferRepository;
import com.delivery.dispatch.domain.OfferStatus;
import com.delivery.order.domain.Order;
import com.delivery.order.domain.OrderRepository;
import com.delivery.restaurant.domain.Restaurant;
import com.delivery.restaurant.domain.RestaurantRepository;
import com.delivery.rider.application.RiderLocationService;
import com.delivery.rider.domain.RiderRepository;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Offers a waiting order to one rider at a time. */
@Service
class OrderDispatcher {

    private static final Duration RETRY_DELAY = Duration.ofSeconds(2);

    private final DispatchQueue queue;
    private final OrderRepository orders;
    private final OfferRepository offers;
    private final RiderRepository riders;
    private final RestaurantRepository restaurants;
    private final RiderLocationService riderLocations;
    private final DispatchProperties properties;

    OrderDispatcher(
            DispatchQueue queue,
            OrderRepository orders,
            OfferRepository offers,
            RiderRepository riders,
            RestaurantRepository restaurants,
            RiderLocationService riderLocations,
            DispatchProperties properties) {
        this.queue = queue;
        this.orders = orders;
        this.offers = offers;
        this.riders = riders;
        this.restaurants = restaurants;
        this.riderLocations = riderLocations;
        this.properties = properties;
    }

    /**
     * Moves one order a step forward. The order is locked first, so an accept, a cancellation and a second worker all
     * wait for each other. Each call changes at most one rider, which rules out deadlocks between orders.
     */
    @Transactional
    public void dispatch(UUID orderId) {
        Order order = orders.findByIdForUpdate(orderId).orElseThrow();
        if (!order.isWaitingForRider()) {
            queue.remove(orderId);
            return;
        }
        Optional<Offer> pending = offers.findLive(orderId);
        if (pending.isEmpty()) {
            offerToNearestRider(order);
        } else if (pending.get().timedOut()) {
            expire(pending.get());
        } else {
            queue.postpone(orderId, RETRY_DELAY);
        }
    }

    private void offerToNearestRider(Order order) {
        Restaurant restaurant = restaurants.findById(order.restaurantId()).orElseThrow();
        List<UUID> nearby = riderLocations.findNearestOnline(restaurant.location(), properties.radiusMeters());
        Optional<UUID> rider = offers.findBestAvailable(order.id(), nearby);
        if (rider.isEmpty()) {
            queue.postpone(order.id(), RETRY_DELAY);
        } else if (riders.reserveSlot(rider.get())) {
            offers.insertPending(order.id(), rider.get(), properties.offerTimeout());
            queue.postpone(order.id(), properties.offerTimeout());
        } else {
            // Another order took the rider's last slot a moment ago, so look for the next rider.
            queue.postpone(order.id(), Duration.ZERO);
        }
    }

    private void expire(Offer offer) {
        offers.updateStatus(offer.id(), OfferStatus.EXPIRED);
        riders.releaseSlot(offer.riderId());
        queue.postpone(offer.orderId(), Duration.ZERO);
    }
}
