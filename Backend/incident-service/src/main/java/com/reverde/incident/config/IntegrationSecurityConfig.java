package com.reverde.incident.config;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;

/** Protect the service integration API while preserving the existing Gateway flow for other routes. */
@Configuration
public class IntegrationSecurityConfig {
    @Bean
    JwtDecoder incidentJwtDecoder(
        @Value("${reverde.security.jwk-uri:http://localhost:8180/realms/reverde/protocol/openid-connect/certs}") String jwks,
        @Value("${reverde.security.issuer:http://localhost:8180/realms/reverde}") String issuer,
        @Value("${reverde.security.service-issuer:http://host.docker.internal:8180/realms/reverde}") String serviceIssuer) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(jwks).build();
        OAuth2TokenValidator<Jwt> claims = jwt -> {
            String actual = jwt.getClaimAsString("iss");
            if ((!issuer.equals(actual) && !serviceIssuer.equals(actual)) || jwt.getAudience() == null
                || !jwt.getAudience().contains("incident-service"))
                return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Invalid issuer or audience", null));
            return OAuth2TokenValidatorResult.success();
        };
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefault(), claims));
        return decoder;
    }
    @Bean @Order(1)
    SecurityFilterChain integration(HttpSecurity http) throws Exception {
        return http.securityMatcher("/api/incidents", "/api/incidents/**")
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth.anyRequest().access((authentication, context) ->
                new AuthorizationDecision("GET".equals(context.getRequest().getMethod()) && allowed(authentication.get()))))
            .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> { })).build();
    }

    @Bean @Order(2)
    SecurityFilterChain existingRoutes(HttpSecurity http) throws Exception {
        return http.csrf(AbstractHttpConfigurer::disable)
            .authorizeHttpRequests(auth -> auth.anyRequest().permitAll()).build();
    }

    static boolean allowed(Authentication authentication) {
        if (!(authentication instanceof JwtAuthenticationToken token) || !token.isAuthenticated()) return false;
        String client = token.getToken().getClaimAsString("azp");
        if ("recovery-service".equals(client)) return true;
        Collection<?> roles = token.getToken().getClaim("realm_access") instanceof Map<?, ?> access
            && access.get("roles") instanceof Collection<?> values ? values : List.of();
        return "reverde-app".equals(client) && (roles.contains("OFFICER") || roles.contains("ADMIN"));
    }
}
