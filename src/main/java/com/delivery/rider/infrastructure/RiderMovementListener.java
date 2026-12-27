package com.delivery.rider.infrastructure;

import com.delivery.rider.domain.RiderMoved;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.stereotype.Component;

/** Turns the Redis messages about moving riders into application events. */
@Component
class RiderMovementListener implements MessageListener {

    private final ApplicationEventPublisher events;

    RiderMovementListener(ApplicationEventPublisher events, RedisMessageListenerContainer container) {
        this.events = events;
        container.addMessageListener(this, ChannelTopic.of(RedisRiderLocationStore.MOVEMENTS));
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        events.publishEvent(new RiderMoved(UUID.fromString(message.toString())));
    }
}
