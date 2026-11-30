package com.reverde.firerisk.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI().info(new Info().title("Reverde | Fire Risk & Weather").version("1.0.0")
            .description("Weather observations, fire-risk assessments, and thresholds.\n\n"
                + "This service exposes CRUD endpoints for weather records, risk assessments, and risk thresholds, "
                + "backed by PostgreSQL. Risk scores and levels are supplied by the client; automatic risk "
                + "calculation is not implemented. Use the centralized gateway Swagger UI to call this service "
                + "through discovery and load balancing."));
    }
}
