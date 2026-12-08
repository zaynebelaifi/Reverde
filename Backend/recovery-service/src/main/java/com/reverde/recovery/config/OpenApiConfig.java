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
            .description("Manage post-fire recovery projects and planting records. "
                + "Recovery validates incident references and reads incident damage assessments through "
                + "the Incident service discovered in Eureka. New project creation also publishes "
                + "RecoveryProjectCreated to RabbitMQ for Resource and Volunteer. "
                + "Use the centralized Gateway Swagger UI for the public API."));
    }
}
