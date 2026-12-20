package com.reverde.recovery.config;

import jakarta.servlet.DispatcherType;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class RecoverySecurityConfig {
    @Bean
    SecurityFilterChain recoverySecurity(HttpSecurity http) throws Exception {
        return http.csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                .requestMatchers(HttpMethod.GET, "/hello", "/actuator/health", "/v3/api-docs", "/v3/api-docs/**",
                    "/swagger-ui.html", "/swagger-ui/**").permitAll()
                .anyRequest().access((authentication, context) -> new AuthorizationDecision(allowed(
                    authentication.get(), context.getRequest().getMethod(), context.getRequest().getServletPath()))))
            .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> { }))
            .build();
    }

    public static boolean allowed(Authentication authentication, String method, String path) {
        if (!(authentication instanceof JwtAuthenticationToken token) || !token.isAuthenticated()) return false;
        var jwt = token.getToken();
        String client = jwt.getClaimAsString("azp");
        if ("reverde-app".equals(client)) {
            Collection<?> roles = jwt.getClaim("realm_access") instanceof Map<?, ?> access
                && access.get("roles") instanceof Collection<?> values ? values : List.of();
            return roles.contains("ADMIN") || (roles.contains("OFFICER") && !"DELETE".equals(method));
        }
        return ("resource-service".equals(client) || "volunteer-service".equals(client))
            && "GET".equals(method)
            && path.matches("/projects/[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");
    }
}
