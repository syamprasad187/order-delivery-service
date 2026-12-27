package com.delivery.tracking.application;

/** Someone who follows an order. */
public interface TrackingClient {

    /** Returns false when the client has disconnected. */
    boolean send(TrackingUpdate update);

    void complete();
}
