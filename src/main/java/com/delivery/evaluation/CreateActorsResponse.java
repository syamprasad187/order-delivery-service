package com.delivery.evaluation;

import java.util.List;
import java.util.UUID;

record CreateActorsResponse(List<RiderActor> riders, List<Actor> restaurants, List<Actor> customers) {

    record RiderActor(UUID id, String token, int capacity) {

        @Override
        public String toString() {
            return "RiderActor[id=" + id + ", token=<hidden>, capacity=" + capacity + "]";
        }
    }

    record Actor(UUID id, String token) {

        @Override
        public String toString() {
            return "Actor[id=" + id + ", token=<hidden>]";
        }
    }
}
