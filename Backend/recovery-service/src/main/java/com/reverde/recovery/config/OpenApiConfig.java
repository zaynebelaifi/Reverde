package com.reverde.recovery.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
            .components(new Components().addSecuritySchemes("bearerAuth", new SecurityScheme()
                .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
            .addSecurityItem(new SecurityRequirement().addList("bearerAuth"))
            .info(new Info()
            .title("Reverde | Recovery & Reforestation")
            .version("1.0.0")
            .description("Manage post-fire recovery projects and planting records. "
                + "Projects and planting records are persisted in service-owned PostgreSQL recovery_db. "
                + "Before project creation, A load-balanced REST client resolves incident-service through Eureka (or uses the configured direct URL) and requires "
                + "a VERIFIED incident with a matching forestZoneId. Read-only project endpoints expose "
                + "incident damage assessments and live forest-zone context. New project creation publishes "
                + "RecoveryProjectCreated to RabbitMQ for Resource and Volunteer. "
                + "Project and planting searches support filtering, sorting, and pagination; status changes "
                + "are audited, and planting inspections calculate survival from each record's latest visit. "
                + "RecoveryProjectCreated uses a transactional outbox with broker confirms and retry. "
                + "The Gateway forwards the validated user ID for audit attribution. "
                + "Use the centralized Gateway Swagger UI with the /recovery prefix."));
    }
}
