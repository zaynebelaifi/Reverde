package com.reverde.volunteer.config;

import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import java.util.List;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.ProblemDetail;

@Configuration
public class OpenApiConfig {
    static final String BEARER = "bearerAuth";
    static final String PUBLIC_PATH = "/hello";

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
            .info(new Info().title("Reverde | Volunteer Coordination").version("1.0.0")
                .description("Volunteer profiles, field activities linked to recovery projects, and registrations.\n\n"
                    + "**Sign in:** every route except /hello needs a Keycloak access token. Click Authorize and paste it.\n\n"
                    + "**Roles:** any signed-in user reads activities; REPORTER can join the volunteer team; VOLUNTEER manages "
                    + "their own enrollments (`/me`); OFFICER and ADMIN manage profiles, activities and registrations.\n\n"
                    + "**Recovery projects:** checked with recovery-service (OpenFeign through Eureka) before an activity is "
                    + "linked: unknown project 404, recovery-service unavailable 503.\n\n"
                    + "**RabbitMQ:** publishes `VolunteerRegistered` (key `volunteer.registered`) and consumes "
                    + "`RecoveryProjectCreated` (queue `volunteers.recovery-project-created`).\n\n"
                    + "Data is stored in the service-owned PostgreSQL `volunteer_db`. Gateway prefix: `/volunteers`."))
            .components(new Components().addSecuritySchemes(BEARER, new SecurityScheme()
                .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")
                .description("Keycloak access token of a signed-in user. Paste the token only, without the word Bearer.")))
            .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }

    /** Documents the shared error body (Problem Details) and the 401 answer on every secured operation. */
    @Bean
    public OpenApiCustomizer errorResponses() {
        return api -> {
            ModelConverters.getInstance().read(ProblemDetail.class).forEach(api.getComponents()::addSchemas);
            Content problem = new Content().addMediaType("application/problem+json",
                new MediaType().schema(new Schema<>().$ref("#/components/schemas/ProblemDetail")));
            api.getPaths().forEach((path, item) -> item.readOperations().forEach(operation -> {
                if (path.equals(PUBLIC_PATH)) {
                    operation.setSecurity(List.of());
                    return;
                }
                operation.getResponses().addApiResponse("401",
                    new ApiResponse().description("No token, or the token is invalid or expired"));
                operation.getResponses().forEach((code, response) -> {
                    if (code.startsWith("4") || code.startsWith("5")) response.setContent(problem);
                });
            }));
        };
    }
}
