package com.reverde.recovery;

import com.reverde.recovery.config.RecoverySecurityConfig;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import static org.assertj.core.api.Assertions.assertThat;

class RecoverySecurityPolicyTest {
    private JwtAuthenticationToken token(String client, String... roles) {
        Jwt jwt = Jwt.withTokenValue("test").header("alg", "RS256").subject("subject")
            .claim("azp", client).claim("realm_access", Map.of("roles", List.of(roles))).build();
        return new JwtAuthenticationToken(jwt, List.of());
    }
    private static final String PROJECT = "/projects/3f2b7c1e-8a4d-4f6b-9c2e-1d5a7b9e0c11";
    @Test void usersHaveExplicitPermissions() {
        assertThat(RecoverySecurityConfig.allowed(token("reverde-app", "REPORTER"), "GET", PROJECT)).isFalse();
        assertThat(RecoverySecurityConfig.allowed(token("reverde-app", "OFFICER"), "POST", "/projects")).isTrue();
        assertThat(RecoverySecurityConfig.allowed(token("reverde-app", "OFFICER"), "DELETE", PROJECT)).isFalse();
        assertThat(RecoverySecurityConfig.allowed(token("reverde-app", "ADMIN"), "DELETE", PROJECT)).isTrue();
    }
    @Test void serviceClientsCanOnlyReadSingleProjects() {
        assertThat(RecoverySecurityConfig.allowed(token("resource-service"), "GET", PROJECT)).isTrue();
        assertThat(RecoverySecurityConfig.allowed(token("volunteer-service"), "GET", PROJECT)).isTrue();
        assertThat(RecoverySecurityConfig.allowed(token("resource-service"), "GET", PROJECT + "/history")).isFalse();
        assertThat(RecoverySecurityConfig.allowed(token("resource-service"), "POST", "/projects")).isFalse();
        assertThat(RecoverySecurityConfig.allowed(token("other-service", "ADMIN"), "GET", PROJECT)).isFalse();
    }
}
