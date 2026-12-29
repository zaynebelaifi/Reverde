package com.reverde.volunteer.client;

import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import com.reverde.volunteer.exception.DependencyUnavailableException;

/** Uses the volunteer-service Keycloak service account to grant the self-selected VOLUNTEER realm role. */
@Component
public class KeycloakAdminClient {
    private final RestClient http;
    private final String realm;

    public KeycloakAdminClient(ServiceTokenProvider tokens,
            @Value("${reverde.security.admin-base-url:http://localhost:8180}") String baseUrl,
            @Value("${reverde.security.realm:reverde}") String realm) {
        this.realm = realm;
        this.http = RestClient.builder().baseUrl(baseUrl).requestInterceptor((request, body, execution) -> {
            request.getHeaders().setBearerAuth(tokens.token());
            return execution.execute(request, body);
        }).build();
    }

    public void grantVolunteerRole(String subject) {
        try {
            Map<?, ?> role = http.get().uri("/admin/realms/{realm}/roles/VOLUNTEER", realm)
                .retrieve().body(Map.class);
            if (role == null || role.get("id") == null) {
                throw new DependencyUnavailableException("Keycloak does not have the VOLUNTEER realm role configured.", null);
            }
            http.post().uri("/admin/realms/{realm}/users/{subject}/role-mappings/realm", realm, subject)
                .body(List.of(Map.of("id", role.get("id").toString(), "name", "VOLUNTEER")))
                .retrieve().toBodilessEntity();
        } catch (DependencyUnavailableException ex) {
            throw ex;
        } catch (RestClientException | IllegalStateException ex) {
            throw new DependencyUnavailableException("Keycloak could not activate this volunteer account. Check the volunteer-service Keycloak service account.", ex);
        }
    }
}
