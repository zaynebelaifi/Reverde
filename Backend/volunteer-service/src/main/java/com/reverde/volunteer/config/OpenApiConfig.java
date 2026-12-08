package com.reverde.volunteer.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI().info(new Info().title("Reverde | Volunteer Coordination").version("1.0.0")
            .description("Manage volunteer profiles, activities linked to recovery projects, and activity registrations. "
                + "Registration checks both records and rejects duplicate volunteer/activity pairs. Data is stored in the "
                + "service-owned PostgreSQL `volunteer_db`. Through the Gateway, prefix endpoints with `/volunteers`. "
                + "A recovery project (UUID) is checked synchronously with recovery-service (`GET /projects/{projectId}` through Eureka) "
                + "before an activity is linked to it: unknown project 404, recovery-service unavailable 503. "
                + "RabbitMQ: publishes `VolunteerRegistered` (key `volunteer.registered`) and consumes `RecoveryProjectCreated` "
                + "(queue `volunteers.recovery-project-created`). See documentation/contracts/volunteer-recovery-contract.md."));
    }
}
