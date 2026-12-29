package com.reverde.incident.config;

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
                .info(new Info()
                        .title("Reverde | Fire Incidents")
                        .version("1.0.0")
                        .description(
                                "Manage forest fire incidents, "
                                        + "incident status transitions, "
                                        + "and associated damage assessments. "
                                        + "Creation and forest-zone changes validate the zone via OpenFeign and Eureka. "
                                        + "Read-only /api/incidents contracts provide id, status and forestZoneId to Biodiversity and Recovery. "
                                        + "Through the API gateway every route except /hello needs a Keycloak access token (realm reverde, client reverde-app); "
                                        + "the gateway passes the user as X-User-Id, X-User-Name and X-User-Role. REPORTER: own reports only; "
                                        + "OFFICER and ADMIN: everything. Calls from other services need a token on /api/incidents only."
                        ))
                .components(new Components().addSecuritySchemes(BEARER, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")
                        .description("Keycloak access token of a signed-in user. Paste the token only, without the word Bearer.")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }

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
                operation.getResponses().forEach((code, response) -> {
                    if (code.startsWith("4") || code.startsWith("5")) response.setContent(problem);
                });
                operation.getResponses().addApiResponse("401",
                        new ApiResponse().description("No token, or the token is invalid or expired"));
            }));
        };
    }
}
