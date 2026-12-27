package com.delivery.payment.application;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("app.payments")
public record PaymentProperties(@NotBlank String webhookSecret) {

    @Override
    public String toString() {
        return "PaymentProperties[webhookSecret=<hidden>]";
    }
}
