package com.delivery.tracking.web;

import com.delivery.tracking.application.TrackingClient;
import com.delivery.tracking.application.TrackingUpdate;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** Sends tracking updates as Server-Sent Events. */
class SseTrackingClient implements TrackingClient {

    private static final Logger log = LoggerFactory.getLogger(SseTrackingClient.class);

    /** Browsers send this back when they reconnect, which shows that they already know how the order ended. */
    static final String LAST_EVENT_ID = "ended";

    private final SseEmitter emitter;

    SseTrackingClient(SseEmitter emitter) {
        this.emitter = emitter;
    }

    @Override
    public boolean send(TrackingUpdate update) {
        try {
            SseEmitter.SseEventBuilder event = SseEmitter.event().data(update, MediaType.APPLICATION_JSON);
            emitter.send(update.status().isFinal() ? event.id(LAST_EVENT_ID) : event);
            return true;
        } catch (IOException | IllegalStateException exception) {
            log.debug("The client following order {} has disconnected", update.orderId(), exception);
            return false;
        }
    }

    @Override
    public void complete() {
        emitter.complete();
    }
}
