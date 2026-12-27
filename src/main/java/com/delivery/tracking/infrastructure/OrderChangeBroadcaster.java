package com.delivery.tracking.infrastructure;

import com.delivery.order.domain.OrderStatusChanged;
import com.delivery.order.domain.RiderAssigned;
import com.delivery.tracking.domain.OrderChanged;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/** Tells every server about a changed order, once the change is committed and visible to them. */
@Component
class OrderChangeBroadcaster implements MessageListener {

    private static final String CHANNEL = "orders:changes";

    private final StringRedisTemplate redis;
    private final ApplicationEventPublisher events;
    private final Executor executor = Executors.newVirtualThreadPerTaskExecutor();

    OrderChangeBroadcaster(
            StringRedisTemplate redis, ApplicationEventPublisher events, RedisMessageListenerContainer container) {
        this.redis = redis;
        this.events = events;
        container.addMessageListener(this, ChannelTopic.of(CHANNEL));
    }

    @TransactionalEventListener
    void onStatusChanged(OrderStatusChanged event) {
        broadcast(event.order().id());
    }

    @TransactionalEventListener
    void onRiderAssigned(RiderAssigned event) {
        broadcast(event.order().id());
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        events.publishEvent(new OrderChanged(UUID.fromString(message.toString())));
    }

    /** Runs on its own thread, so a slow Redis never delays the request that changed the order. */
    private void broadcast(UUID orderId) {
        executor.execute(() -> redis.convertAndSend(CHANNEL, orderId.toString()));
    }
}
