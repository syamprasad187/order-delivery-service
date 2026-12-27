package com.delivery.account.domain;

import com.delivery.shared.security.Role;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Someone who can use the API. Accounts without credentials cannot log in with a password. */
public record Account(UUID id, String name, Role role, @Nullable Credentials credentials) {

    public static Account withCredentials(String name, Role role, Credentials credentials) {
        return new Account(UUID.randomUUID(), name, role, credentials);
    }

    public static Account withoutCredentials(String name, Role role) {
        return new Account(UUID.randomUUID(), name, role, null);
    }
}
