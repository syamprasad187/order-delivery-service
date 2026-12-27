package com.delivery.support.domain;

/** Why an order takes longer than it should. */
public enum DelayReason {
    AWAITING_PAYMENT("the payment has not arrived yet"),
    RESTAURANT_SLOW("the restaurant needed more time than usual to prepare the food"),
    NO_RIDER_AVAILABLE("no rider was available near the restaurant"),
    RIDERS_NOT_ACCEPTING("the riders who were asked did not accept in time"),
    RIDER_SLOW_TO_PICK_UP("the rider needed more time than usual to reach the restaurant"),
    RIDER_OFFLINE("the rider's phone has stopped reporting its position"),
    DELIVERY_SLOW("the trip to the customer took longer than usual");

    private final String description;

    DelayReason(String description) {
        this.description = description;
    }

    public String description() {
        return description;
    }
}
