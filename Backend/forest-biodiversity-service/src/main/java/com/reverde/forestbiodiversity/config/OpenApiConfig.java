package com.reverde.forestbiodiversity.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI().info(new Info().title("Reverde | Forest & Biodiversity").version("1.0.0")
            .description("Manage forest zones, species, zone-species links, and biodiversity observations. "
                + "Through the API Gateway, prefix endpoints with `/forests`. Data is persisted in service-owned "
                + "PostgreSQL `forest_db`. Forest-zone incident history calls incident-service via OpenFeign and Eureka; "
                + "basic zone reads stay local. Approved biodiversity observations publish a best-effort "
                + "BiodiversityObservationApproved event to RabbitMQ; broker outages do not fail the HTTP review."));
    }
}
