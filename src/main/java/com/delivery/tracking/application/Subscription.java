package com.delivery.tracking.application;

import com.delivery.order.domain.Order;
import com.delivery.shared.geo.GeoPoint;
import java.util.UUID;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.BiFunction;
import java.util.function.UnaryOperator;

/** One client following one order. */
final class Subscription {

    private final GeoPoint restaurant;
    private final TrackingClient client;
    private final Lock lock = new ReentrantLock();
    private volatile Order order;

    Subscription(Order order, GeoPoint restaurant, TrackingClient client) {
        this.order = order;
        this.restaurant = restaurant;
        this.client = client;
    }

    boolean follows(UUID orderId) {
        return order.id().equals(orderId);
    }

    boolean isCarriedBy(UUID riderId) {
        return riderId.equals(order.riderId());
    }

    /**
     * Reads the state while holding the lock, so an older state can never arrive after a newer one. Returns false when
     * nothing more will follow.
     */
    boolean refresh(UnaryOperator<Order> loadOrder, BiFunction<Order, GeoPoint, TrackingUpdate> describe) {
        lock.lock();
        try {
            order = loadOrder.apply(order);
            boolean connected = client.send(describe.apply(order, restaurant));
            if (order.status().isFinal()) {
                client.complete();
                return false;
            }
            return connected;
        } finally {
            lock.unlock();
        }
    }

    void end() {
        client.complete();
    }
}
