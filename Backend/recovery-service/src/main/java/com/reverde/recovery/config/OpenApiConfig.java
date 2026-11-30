package com.reverde.recovery.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI().info(new Info()
            .title("Reverde | Recovery & Reforestation")
            .version("1.0.0")
            .description("Manage post-fire recovery projects and their planting records. "
                + "This first implementation stores data in memory for local development; "
                + "records are cleared when the service restarts. Persistent database storage "
                + "and authentication are not configured yet. Use the centralized Gateway Swagger UI."));
    }
}
