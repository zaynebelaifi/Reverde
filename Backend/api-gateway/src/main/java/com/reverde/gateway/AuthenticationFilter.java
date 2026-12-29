package com.reverde.gateway;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.PathContainer;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;
import reactor.core.publisher.Mono;

/**
 * Login check with Keycloak. On protected paths a request needs a valid access token
 * from the Keycloak realm "reverde", issued to the app client; otherwise it is answered 401 here and never reaches the
 * service. The token's signature is checked with Keycloak's public keys (JWKS, fetched once and cached), plus its
 * expiry, its realm and the client it was issued to. Checked user identity is passed on in X-User-* headers.
 * Those headers are first removed from every request, on every route, so a client can never send its own.
 * Calls between services go through Eureka directly, not through the gateway, so they are not affected.
 */
@Component
public class AuthenticationFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(AuthenticationFilter.class);
    public static final String USER_ID = "X-User-Id";
    public static final String USER_NAME = "X-User-Name";
    public static final String USER_EMAIL = "X-User-Email";
    public static final String USER_ROLE = "X-User-Role";
    /** Strongest first: a user with several of these roles gets the first one. */
    private static final List<String> ROLES = List.of("ADMIN", "OFFICER", "VOLUNTEER", "REPORTER");

    private final ReactiveJwtDecoder decoder;
    private final List<PathPattern> protectedPaths;
    private final List<PathPattern> protectedWritePaths;
    private final List<PathPattern> publicPaths;
    private final List<PathPattern> officerPaths;
    private final List<PathPattern> officerWritePaths;
    private final List<PathPattern> adminPaths;

    public AuthenticationFilter(AuthSettings settings, ReactiveJwtDecoder keycloakJwtDecoder) {
        this.decoder = keycloakJwtDecoder;
        PathPatternParser parser = PathPatternParser.defaultInstance;
        this.protectedPaths = settings.protectedPaths().stream().map(parser::parse).toList();
        this.protectedWritePaths = settings.protectedWritePaths().stream().map(parser::parse).toList();
        this.publicPaths = settings.publicPaths().stream().map(parser::parse).toList();
        this.officerPaths = settings.officerPaths().stream().map(parser::parse).toList();
        this.officerWritePaths = settings.officerWritePaths().stream().map(parser::parse).toList();
        this.adminPaths = settings.adminPaths().stream().map(parser::parse).toList();
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        var request = exchange.getRequest();
        PathContainer path = request.getPath().pathWithinApplication();
        boolean safeMethod = request.getMethod() == HttpMethod.GET || request.getMethod() == HttpMethod.HEAD
                || request.getMethod() == HttpMethod.OPTIONS;
        boolean protectedRoute = protectedPaths.stream().anyMatch(p -> p.matches(path));
        boolean protectedWrite = !safeMethod && protectedWritePaths.stream().anyMatch(p -> p.matches(path));
        boolean needsLogin = (protectedRoute || protectedWrite)
                && publicPaths.stream().noneMatch(p -> p.matches(path));
        if (!needsLogin) return chain.filter(withUser(exchange, null));

        String authorization = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authorization == null || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return problem(exchange, HttpStatus.UNAUTHORIZED, "Log in first: the token is missing or has expired");
        }
        return decoder.decode(authorization.substring(7).trim())
                .map(AuthenticationFilter::user)
                .flatMap(user -> {
                    boolean officerOnly = officerPaths.stream().anyMatch(p -> p.matches(path))
                            || (!safeMethod && officerWritePaths.stream().anyMatch(p -> p.matches(path)));
                    boolean adminOnly = adminPaths.stream().anyMatch(p -> p.matches(path));
                    if (adminOnly && !user.role().equals("ADMIN")) {
                        return problem(exchange, HttpStatus.FORBIDDEN,
                                "This forest operation requires an ADMIN account");
                    }
                    if (officerOnly && !user.role().equals("OFFICER") && !user.role().equals("ADMIN")) {
                        return problem(exchange, HttpStatus.FORBIDDEN,
                                "This forest operation requires an OFFICER or ADMIN account");
                    }
                    return chain.filter(withUser(exchange, user));
                })
                .onErrorResume(BadJwtException.class, e ->
                        problem(exchange, HttpStatus.UNAUTHORIZED, "Log in first: the token is missing or has expired"))
                .onErrorResume(org.springframework.security.oauth2.jwt.JwtException.class, e -> {
                    // Not a bad token: the gateway could not get Keycloak's keys.
                    log.warn("Cannot check the login token: {}", e.getMessage());
                    return problem(exchange, HttpStatus.SERVICE_UNAVAILABLE,
                            "The login server (Keycloak) is unavailable. Start it and try again.");
                });
    }

    private static ServerWebExchange withUser(ServerWebExchange exchange, User user) {
        return exchange.mutate().request(builder -> builder.headers(headers -> {
            headers.remove(USER_ID);
            headers.remove(USER_NAME);
            headers.remove(USER_EMAIL);
            headers.remove(USER_ROLE);
            if (user != null) {
                headers.set(USER_ID, user.id());
                headers.set(USER_NAME, URLEncoder.encode(user.name(), StandardCharsets.UTF_8));
                headers.set(USER_EMAIL, URLEncoder.encode(user.email(), StandardCharsets.UTF_8));
                headers.set(USER_ROLE, user.role());
            }
        })).build();
    }

    /** The user in a checked Keycloak access token. */
    static User user(Jwt jwt) {
        String name = firstText(jwt.getClaimAsString("name"), jwt.getClaimAsString("preferred_username"),
                jwt.getClaimAsString("email"));
        String email = firstText(jwt.getClaimAsString("email"));
        Collection<?> roles = List.of();
        if (jwt.getClaim("realm_access") instanceof Map<?, ?> realmAccess && realmAccess.get("roles") instanceof Collection<?> list) {
            roles = list;
        }
        final Collection<?> granted = roles;
        String role = ROLES.stream().filter(granted::contains).findFirst().orElse("REPORTER"); // fewest rights
        return new User(jwt.getSubject(), name.length() > 100 ? name.substring(0, 100) : name,
                email.length() > 254 ? email.substring(0, 254) : email, role);
    }

    private static String firstText(String... values) {
        for (String value : values) if (value != null && !value.isBlank()) return value.trim();
        return "";
    }

    private Mono<Void> problem(ServerWebExchange exchange, HttpStatus status, String detail) {
        var response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        if (status == HttpStatus.UNAUTHORIZED) response.getHeaders().set(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        byte[] body = ("{\"status\":" + status.value() + ",\"title\":\"" + status.getReasonPhrase()
                + "\",\"detail\":\"" + detail + "\"}").getBytes(StandardCharsets.UTF_8);
        DataBuffer buffer = response.bufferFactory().wrap(body);
        return response.writeWith(Mono.just(buffer));
    }

    /** Before the routes' own filters (StripPrefix), so the paths above are the public /incidents/... paths. */
    @Override
    public int getOrder() {
        return -1;
    }

    record User(String id, String name, String email, String role) {
        User {
            if (id == null || id.isBlank()) throw new BadJwtException("The token has no subject");
        }
    }

    /**
     * Expiry, realm and client checks added to the signature check. The issuer is compared by realm only, because
     * Keycloak writes the host the app used (localhost, 10.0.2.2 for the Android emulator, the PC's address on Wi-Fi);
     * the signature with the realm's own keys is what proves the token is genuine.
     */
    static OAuth2TokenValidator<Jwt> validator(AuthSettings settings) {
        String realmSuffix = "/realms/" + settings.realm();
        OAuth2TokenValidator<Jwt> realm = jwt -> {
            String issuer = jwt.getClaimAsString("iss");
            return issuer != null && issuer.endsWith(realmSuffix) ? OAuth2TokenValidatorResult.success()
                    : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Token from another realm", null));
        };
        OAuth2TokenValidator<Jwt> client = jwt -> settings.clientId().equals(jwt.getClaimAsString("azp"))
                ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Token issued to another client", null));
        OAuth2TokenValidator<Jwt> accessToken = jwt -> {
            String type = jwt.getClaimAsString("typ");
            return type == null || "Bearer".equalsIgnoreCase(type) ? OAuth2TokenValidatorResult.success()
                    : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Not an access token", null));
        };
        return new DelegatingOAuth2TokenValidator<>(new JwtTimestampValidator(), realm, client, accessToken);
    }

    @ConfigurationProperties("reverde.auth")
    public record AuthSettings(String jwkSetUri, String realm, String clientId,
                               List<String> protectedPaths, List<String> protectedWritePaths,
                               List<String> publicPaths, List<String> officerPaths,
                               List<String> officerWritePaths, List<String> adminPaths) {
        public AuthSettings {
            realm = realm == null || realm.isBlank() ? "reverde" : realm;
            clientId = clientId == null || clientId.isBlank() ? "reverde-app" : clientId;
            protectedPaths = protectedPaths == null ? List.of() : List.copyOf(protectedPaths);
            protectedWritePaths = protectedWritePaths == null ? List.of() : List.copyOf(protectedWritePaths);
            publicPaths = publicPaths == null ? List.of() : List.copyOf(publicPaths);
            officerPaths = officerPaths == null ? List.of() : List.copyOf(officerPaths);
            officerWritePaths = officerWritePaths == null ? List.of() : List.copyOf(officerWritePaths);
            adminPaths = adminPaths == null ? List.of() : List.copyOf(adminPaths);
        }
    }

    @Configuration
    @EnableConfigurationProperties(AuthSettings.class)
    static class Settings {
        /** Keycloak's public keys are fetched on the first login check and cached; the gateway starts without Keycloak. */
        @Bean
        ReactiveJwtDecoder keycloakJwtDecoder(AuthSettings settings) {
            if (settings.jwkSetUri() == null || settings.jwkSetUri().isBlank()) {
                throw new IllegalStateException("reverde.auth.jwk-set-uri (Keycloak's JWKS address) is required");
            }
            NimbusReactiveJwtDecoder decoder = NimbusReactiveJwtDecoder.withJwkSetUri(settings.jwkSetUri()).build();
            decoder.setJwtValidator(validator(settings));
            return decoder;
        }
    }
}
