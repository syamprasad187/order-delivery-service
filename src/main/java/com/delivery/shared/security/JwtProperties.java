package com.delivery.shared.security;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** The secret needs at least 256 bits because tokens are signed with HMAC-SHA256. */
@Validated
@ConfigurationProperties("app.security.jwt")
public record JwtProperties(
        @NotNull @Size(min = 32) String secret,
        @NotNull Duration timeToLive) {

    @Override
    public String toString() {
        return "JwtProperties[secret=<hidden>, timeToLive=" + timeToLive + "]";
    }
}
