package com.delivery.account.web;

import com.delivery.account.application.AuthSession;
import com.delivery.shared.security.Role;
import java.time.Instant;
import java.util.UUID;

record AuthResponse(UUID id, Role role, String token, Instant expiresAt) {

    static AuthResponse from(AuthSession session) {
        return new AuthResponse(
                session.user().id(), session.user().role(), session.token().value(), session.token().expiresAt());
    }

    @Override
    public String toString() {
        return "AuthResponse[id=" + id + ", role=" + role + ", token=<hidden>]";
    }
}
