package com.delivery.account.application;

import com.delivery.shared.geo.GeoPoint;
import com.delivery.shared.security.Role;
import org.jspecify.annotations.Nullable;

/** Location applies to restaurants only, and capacity to riders only. */
public record NewAccount(
        String email,
        String password,
        String name,
        Role role,
        @Nullable GeoPoint location,
        @Nullable Integer capacity) {

    @Override
    public String toString() {
        return "NewAccount[email=" + email + ", role=" + role + "]";
    }
}
