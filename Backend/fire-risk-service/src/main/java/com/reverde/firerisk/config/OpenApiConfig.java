package com.reverde.firerisk.config;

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
                        .title("Reverde | Fire Risk & Weather")
                        .version("1.0.0")
                        .description("Weather records, fire risk assessments and risk thresholds of the forest zones.\n\n"
                                + "The risk is a score from 0 to 100. It is predicted by Analytics from a weather record, "
                                + "calculated by local rules when Analytics is not available, or entered by an officer.\n\n"
                                + "**Sign in:** every route except /hello needs a Keycloak access token. Click Authorize and paste it.\n\n"
                                + "**Roles:** REPORTER reads, OFFICER and ADMIN also change weather and risk data, only ADMIN changes thresholds."))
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
