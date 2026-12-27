package com.delivery.tracking.application;

import com.delivery.order.application.OrderService;
import com.delivery.order.domain.Order;
import com.delivery.order.domain.OrderRepository;
import com.delivery.restaurant.domain.RestaurantRepository;
import com.delivery.rider.application.RiderLocationService;
import com.delivery.rider.domain.RiderMoved;
import com.delivery.shared.geo.GeoPoint;
import com.delivery.shared.security.AuthenticatedUser;
import com.delivery.tracking.domain.EtaCalculator;
import com.delivery.tracking.domain.OrderChanged;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/** Sends the current state of an order to everyone following it, whenever something changes. */
@Service
public class TrackingService {

    private static final Logger log = LoggerFactory.getLogger(TrackingService.class);

    private final OrderService orderService;
    private final OrderRepository orders;
    private final RestaurantRepository restaurants;
    private final RiderLocationService riderLocations;
    private final Clock clock;
    private final Set<Subscription> subscriptions = ConcurrentHashMap.newKeySet();
    /** A slow client blocks only its own thread. */
    private final Executor executor = Executors.newVirtualThreadPerTaskExecutor();

    TrackingService(
            OrderService orderService,
            OrderRepository orders,
            RestaurantRepository restaurants,
            RiderLocationService riderLocations,
            Clock clock) {
        this.orderService = orderService;
        this.orders = orders;
        this.restaurants = restaurants;
        this.riderLocations = riderLocations;
        this.clock = clock;
    }

    /** Sends the current state at once. Returns an action that ends the subscription. */
    public Runnable subscribe(UUID orderId, AuthenticatedUser user, TrackingClient client) {
        Order order = orderService.get(orderId, user);
        Subscription subscription = new Subscription(order, restaurantOf(order), client);
        subscriptions.add(subscription);
        // Loads the order again, because it may have changed before the subscription was added.
        refresh(subscription, this::reload);
        return () -> subscriptions.remove(subscription);
    }

    public TrackingUpdate currentState(Order order) {
        return describe(order, restaurantOf(order));
    }

    public Duration deliveryTime(Order order) {
        return EtaCalculator.deliveryTime(order, restaurantOf(order));
    }

    @EventListener
    void onOrderChanged(OrderChanged event) {
        refreshIf(subscription -> subscription.follows(event.orderId()), this::reload);
    }

    /** Needs no database access, because the order itself has not changed. */
    @EventListener
    void onRiderMoved(RiderMoved event) {
        refreshIf(subscription -> subscription.isCarriedBy(event.riderId()), UnaryOperator.identity());
    }

    /** Keeps connections open, moves the estimate forward, and repairs anything a lost message left out of date. */
    @Scheduled(fixedDelayString = "PT15S")
    void refreshAll() {
        refreshIf(subscription -> true, this::reload);
    }

    /** Open streams would otherwise hold up a shutdown. Clients reconnect to the new version by themselves. */
    @EventListener(ContextClosedEvent.class)
    void disconnectAll() {
        subscriptions.forEach(Subscription::end);
    }

    private void refreshIf(Predicate<Subscription> condition, UnaryOperator<Order> loadOrder) {
        subscriptions.stream().filter(condition).forEach(subscription -> refresh(subscription, loadOrder));
    }

    private void refresh(Subscription subscription, UnaryOperator<Order> loadOrder) {
        executor.execute(() -> {
            try {
                if (!subscription.refresh(loadOrder, this::describe)) {
                    subscriptions.remove(subscription);
                }
            } catch (RuntimeException exception) {
                log.warn("A tracking update failed. The next one will catch up", exception);
            }
        });
    }

    private GeoPoint restaurantOf(Order order) {
        return restaurants.findById(order.restaurantId()).orElseThrow().location();
    }

    private Order reload(Order order) {
        return orders.findById(order.id()).orElseThrow();
    }

    private TrackingUpdate describe(Order order, GeoPoint restaurant) {
        Instant now = clock.instant();
        if (order.status().isFinal()) {
            return new TrackingUpdate(order.id(), order.status(), order.riderId(), null, null, null, now);
        }
        GeoPoint rider = Optional.ofNullable(order.riderId()).flatMap(this::locate).orElse(null);
        Duration remaining = EtaCalculator.remaining(order, restaurant, rider, now);
        return new TrackingUpdate(
                order.id(), order.status(), order.riderId(), rider, remaining.toSeconds(), now.plus(remaining), now);
    }

    /** Status updates matter more than the position, so they continue while Redis is down. */
    private Optional<GeoPoint> locate(UUID riderId) {
        try {
            return riderLocations.locate(riderId);
        } catch (DataAccessException exception) {
            log.warn("The position of rider {} is unavailable", riderId, exception);
            return Optional.empty();
        }
    }
}
