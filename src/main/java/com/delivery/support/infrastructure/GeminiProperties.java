package com.delivery.support.infrastructure;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** The models are tried in the given order. Without a key, the assistant is switched off. */
@Validated
@ConfigurationProperties("app.support.gemini")
record GeminiProperties(@NotBlank String baseUrl, String apiKey, @NotEmpty List<String> models) {

    @Override
    public String toString() {
        return "GeminiProperties[baseUrl=" + baseUrl + ", apiKey=<hidden>, models=" + models + "]";
    }
}
