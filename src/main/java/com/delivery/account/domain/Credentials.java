package com.delivery.account.domain;

import java.util.Locale;

public record Credentials(String email, String passwordHash) {

    public Credentials {
        email = normalizeEmail(email);
    }

    public static String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    @Override
    public String toString() {
        return "Credentials[email=" + email + ", passwordHash=<hidden>]";
    }
}
