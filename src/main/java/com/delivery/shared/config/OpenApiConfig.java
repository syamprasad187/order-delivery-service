package com.delivery.shared.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class OpenApiConfig {

    @Bean
    OpenAPI openApi(ApiDocsProperties properties) {
        return new OpenAPI().info(new Info()
                .title(properties.title())
                .description(properties.description())
                .version(properties.version()));
    }
}
