package com.delivery.shared.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Display details of the public API documentation. */
@Validated
@ConfigurationProperties("app.api-docs")
public record ApiDocsProperties(
        @NotBlank String title,
        @NotBlank String description,
        @NotBlank String version) {
}
