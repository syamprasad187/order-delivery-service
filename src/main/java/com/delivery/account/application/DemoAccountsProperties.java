package com.delivery.account.application;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.demo-accounts")
public record DemoAccountsProperties(boolean enabled, String password) {

    private static final int MIN_PASSWORD_LENGTH = 8;

    public DemoAccountsProperties {
        if (enabled && (password == null || password.length() < MIN_PASSWORD_LENGTH)) {
            throw new IllegalArgumentException(
                    "DEMO_ACCOUNTS_PASSWORD needs at least " + MIN_PASSWORD_LENGTH + " characters");
        }
    }

    @Override
    public String toString() {
        return "DemoAccountsProperties[enabled=" + enabled + ", password=<hidden>]";
    }
}
