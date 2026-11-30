package com.reverde.resource.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI().info(new Info().title("Reverde | Equipment & Resources").version("1.0.0")
            .description("Equipment categories, inventory, low-stock alerts, and allocations to recovery projects.\n\n"
                + "Persistence: PostgreSQL `resource_db` (Flyway migrations). Allocations lock the equipment row, "
                + "reject requests above the available stock with 409, and publish `ResourceAllocated` after commit. "
                + "Through the gateway, every path is prefixed with `/resources` "
                + "(e.g. `GET /resources/api/equipment`). Authentication is not enforced yet."));
    }
}
