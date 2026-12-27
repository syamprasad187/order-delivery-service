package com.delivery.payment.application;

import com.delivery.shared.error.ApplicationException;
import com.delivery.shared.error.ErrorCategory;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** Proves that a webhook was sent by the payment provider, recently, and without being changed on the way. */
@Component
public class WebhookSignatureVerifier {

    private static final Pattern HEADER = Pattern.compile("t=(\\d{1,12}),\\s*v1=([0-9a-fA-F]{64})");
    private static final Duration MAX_AGE = Duration.ofMinutes(5);
    private static final String ALGORITHM = "HmacSHA256";

    private final SecretKeySpec key;
    private final Clock clock;

    WebhookSignatureVerifier(PaymentProperties properties, Clock clock) {
        this.key = new SecretKeySpec(properties.webhookSecret().getBytes(StandardCharsets.UTF_8), ALGORITHM);
        this.clock = clock;
    }

    public void verify(@Nullable String header, byte[] body) {
        Matcher matcher = HEADER.matcher(header == null ? "" : header);
        if (!matcher.matches() || !isAuthentic(matcher.group(1), matcher.group(2), body)) {
            throw rejected("The webhook signature is not valid");
        }
        Instant signedAt = Instant.ofEpochSecond(Long.parseLong(matcher.group(1)));
        if (Duration.between(signedAt, clock.instant()).abs().compareTo(MAX_AGE) > 0) {
            throw rejected("The webhook signature is too old");
        }
    }

    private boolean isAuthentic(String timestamp, String signature, byte[] body) {
        // MessageDigest.isEqual takes the same time for every wrong value, so a signature cannot be guessed byte by byte.
        return MessageDigest.isEqual(sign(timestamp, body), HexFormat.of().parseHex(signature));
    }

    private byte[] sign(String timestamp, byte[] body) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(key);
            mac.update((timestamp + ".").getBytes(StandardCharsets.UTF_8));
            return mac.doFinal(body);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("HMAC-SHA256 is not available", exception);
        }
    }

    private static ApplicationException rejected(String message) {
        return new ApplicationException(ErrorCategory.UNAUTHENTICATED, "INVALID_SIGNATURE", message);
    }
}
