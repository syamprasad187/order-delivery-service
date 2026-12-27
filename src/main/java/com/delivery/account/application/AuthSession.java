package com.delivery.account.application;

import com.delivery.shared.security.AccessToken;
import com.delivery.shared.security.AuthenticatedUser;

public record AuthSession(AuthenticatedUser user, AccessToken token) {
}
