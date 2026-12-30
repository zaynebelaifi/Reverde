package com.reverde.resource.config;

import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.PathItem.HttpMethod;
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
                .info(new Info().title("Reverde | Equipment & Resources").version("1.0.0")
                        .description("Equipment categories, inventory, low-stock alerts, and allocations to recovery projects.\n\n"
                                + "**Sign in:** every route except /hello needs a Keycloak access token. Click Authorize and paste it.\n\n"
                                + "**Roles:** any signed-in user reads; only OFFICER and ADMIN create, change or delete.\n\n"
                                + "**Allocations** lock the equipment row, reject requests above the available stock with 409, "
                                + "check the recovery project with recovery-service (OpenFeign through Eureka: 404 / 503), "
                                + "and publish `ResourceAllocated` to RabbitMQ after commit.\n\n"
                                + "Data is stored in the service-owned PostgreSQL `resource_db`. Gateway prefix: `/resources`."))
                .components(new Components().addSecuritySchemes(BEARER, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")
                        .description("Keycloak access token of a signed-in user. Paste the token only, without the word Bearer.")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }

    /** Documents the shared error body (Problem Details), 401 everywhere and 403 on writes, as CallerInterceptor applies them. */
    @Bean
    public OpenApiCustomizer errorResponses() {
        return api -> {
            ModelConverters.getInstance().read(ProblemDetail.class).forEach(api.getComponents()::addSchemas);
            Content problem = new Content().addMediaType("application/problem+json",
                    new MediaType().schema(new Schema<>().$ref("#/components/schemas/ProblemDetail")));
            api.getPaths().forEach((path, item) -> item.readOperationsMap().forEach((method, operation) -> {
                if (path.equals(PUBLIC_PATH)) {
                    operation.setSecurity(List.of());
                    return;
                }
                operation.getResponses().addApiResponse("401",
                        new ApiResponse().description("No token, or the token is invalid or expired"));
                if (method != HttpMethod.GET) {
                    operation.getResponses().addApiResponse("403",
                            new ApiResponse().description("Only an officer or administrator can do this"));
                }
                operation.getResponses().forEach((code, response) -> {
                    if (code.startsWith("4") || code.startsWith("5")) response.setContent(problem);
                });
            }));
        };
    }
}
