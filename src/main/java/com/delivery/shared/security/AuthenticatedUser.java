package com.delivery.shared.security;

import java.util.UUID;

/** The caller of the current request, taken from a verified access token. */
public record AuthenticatedUser(UUID id, Role role) {
}
