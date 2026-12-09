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
                + "Projects and planting records are persisted in service-owned PostgreSQL recovery_db. "
                + "Before project creation, OpenFeign resolves incident-service through Eureka and requires "
                + "a VERIFIED incident with a matching forestZoneId. Read-only project endpoints expose "
                + "incident damage assessments and live forest-zone context. New project creation publishes "
                + "RecoveryProjectCreated to RabbitMQ for Resource and Volunteer. "
                + "Events are published after the database commit. Authentication is not configured yet. "
                + "Use the centralized Gateway Swagger UI with the /recovery prefix."));
    }
}
