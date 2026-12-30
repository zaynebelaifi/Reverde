package com.reverde.gateway;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.HashSet;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.cloud.client.DefaultServiceInstance;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.discovery.ReactiveDiscoveryClient;
import reactor.core.publisher.Flux;
import org.springframework.context.annotation.Bean;
import org.springframework.test.web.reactive.server.WebTestClient;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {"eureka.client.enabled=false"}, classes = {ApiGatewayApplication.class, GatewayRoutingTest.Registry.class})
class GatewayRoutingTest {
    private static final List<String> SERVICES = List.of("FOREST-BIODIVERSITY", "FIRE-RISK", "INCIDENT",
        "RECOVERY", "VOLUNTEER", "RESOURCE", "ANALYTICS");
    private static final List<String> PREFIXES = List.of("forests", "fire-risk", "incidents",
        "recovery", "volunteers", "resources", "analytics");
    /** Stands in for the Keycloak realm's signing key; OTHER_KEY is an attacker's key. */
    private static final java.security.KeyPair REALM_KEY = rsa();
    private static final java.security.KeyPair OTHER_KEY = rsa();
    private static final String ISSUER = "http://localhost:8180/realms/reverde";
    private static final String USER = "6f1c2d3e-4b5a-4c7d-8e9f-0a1b2c3d4e5f";
    private static final HttpServer FIRST = server();
    private static final HttpServer SECOND = server();
    private static volatile boolean resourceAvailable = true;
    private static volatile boolean incidentCopyStopped = false;
    private static final int CLOSED_PORT = closedPort();
    @Autowired WebTestClient client;

    private static int closedPort() {
        try (var socket = new java.net.ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (java.io.IOException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static HttpServer server() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", exchange -> {
                String body = "{\"path\":\"" + exchange.getRequestURI() + "\",\"port\":"
                    + server.getAddress().getPort() + ",\"requestId\":\""
                    + exchange.getRequestHeaders().getFirst("X-Request-Id") + "\",\"userId\":\""
                    + exchange.getRequestHeaders().getFirst("X-User-Id") + "\",\"userName\":\""
                    + exchange.getRequestHeaders().getFirst("X-User-Name") + "\",\"userRole\":\""
                    + exchange.getRequestHeaders().getFirst("X-User-Role") + "\",\"userEmail\":\""
                    + exchange.getRequestHeaders().getFirst("X-User-Email") + "\"}";
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.close();
            });
            server.start();
            return server;
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }

    @AfterAll static void stop() { FIRST.stop(0); SECOND.stop(0); }

    @Test void forwardsEveryServiceAndPreservesQueryAndCorrelation() {
        for (String prefix : PREFIXES) {
            client.get().uri("/" + prefix + "/hello?check=1").header("X-Request-Id", "route-test")
                .exchange().expectStatus().isOk().expectHeader().valueEquals("X-Request-Id", "route-test")
                .expectBody().jsonPath("$.path").isEqualTo("/hello?check=1")
                .jsonPath("$.requestId").isEqualTo("route-test");
        }
    }

    @Test void balancesAcrossTwoDiscoveredInstances() {
        Set<Integer> ports = new HashSet<>();
        IntStream.range(0, 8).forEach(index -> client.get().uri("/incidents/hello").exchange()
            .expectStatus().isOk().expectBody().jsonPath("$.port").value(value -> ports.add(((Number) value).intValue())));
        assertThat(ports).containsExactlyInAnyOrder(FIRST.getAddress().getPort(), SECOND.getAddress().getPort());
    }

    @Test void incidentReadsSurviveAStoppedCopy() {
        incidentCopyStopped = true;
        try {
            IntStream.range(0, 6).forEach(index -> client.get().uri("/incidents/hello").exchange()
                .expectStatus().isOk().expectBody().jsonPath("$.port").isEqualTo(FIRST.getAddress().getPort()));
        } finally { incidentCopyStopped = false; }
    }

    @Test void exposesSevenDocumentationChoicesAndServesSwaggerUi() {
        client.get().uri("/v3/api-docs/swagger-config").exchange().expectStatus().isOk()
            .expectBody().jsonPath("$.urls.length()").isEqualTo(7);
        client.get().uri("/webjars/swagger-ui/index.html").exchange().expectStatus().isOk();
        client.get().uri("/incidents/v3/api-docs").exchange().expectStatus().isOk()
            .expectBody().jsonPath("$.path").isEqualTo("/v3/api-docs");
        client.get().uri("/analytics/openapi.json").exchange().expectStatus().isOk()
            .expectBody().jsonPath("$.path").isEqualTo("/openapi.json");
    }

    @Test void acceptsWebAndMobilePreflightButRejectsUnknownOrigins() {
        for (String origin : List.of("http://localhost:4200", "http://localhost:8100", "https://localhost", "capacitor://localhost")) {
            client.options().uri("/incidents/hello").header("Origin", origin)
                .header("Access-Control-Request-Method", "GET").exchange().expectStatus().isOk()
                .expectHeader().valueEquals("Access-Control-Allow-Origin", origin);
        }
        client.options().uri("/incidents/hello").header("Origin", "https://unknown.example")
            .header("Access-Control-Request-Method", "GET").exchange().expectStatus().isForbidden();
        client.get().uri("/incidents/hello").header("Origin", "http://localhost:4200")
            .exchange().expectStatus().isOk()
            .expectHeader().valueEquals("Access-Control-Allow-Origin", "http://localhost:4200");
    }

    private static java.security.KeyPair rsa() {
        try {
            java.security.KeyPairGenerator generator = java.security.KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** A Keycloak-like access token: realm roles in realm_access.roles, app client in azp. */
    private static String token(java.security.KeyPair key, String issuer, String client, String subject, String name,
                                java.time.Duration validFor, String... roles) {
        try {
            java.time.Instant now = java.time.Instant.now();
            com.nimbusds.jwt.JWTClaimsSet claims = new com.nimbusds.jwt.JWTClaimsSet.Builder()
                .issuer(issuer).subject(subject).claim("azp", client).claim("typ", "Bearer")
                .claim("name", name).claim("preferred_username", "user@reverde.tn")
                .claim("email", "user@reverde.tn")
                .claim("realm_access", java.util.Map.of("roles", List.of(roles)))
                .issueTime(java.util.Date.from(now.minusSeconds(60))).expirationTime(java.util.Date.from(now.plus(validFor)))
                .build();
            com.nimbusds.jwt.SignedJWT jwt = new com.nimbusds.jwt.SignedJWT(
                new com.nimbusds.jose.JWSHeader.Builder(com.nimbusds.jose.JWSAlgorithm.RS256).keyID("test").build(), claims);
            jwt.sign(new com.nimbusds.jose.crypto.RSASSASigner(key.getPrivate()));
            return jwt.serialize();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String token(String name, String... roles) {
        return token(REALM_KEY, ISSUER, "reverde-app", USER, name, java.time.Duration.ofMinutes(15), roles);
    }

    @Test void incidentRoutesNeedALoginButTheirStatusAndDocsDoNot() {
        client.get().uri("/incidents/fire-incidents").exchange().expectStatus().isUnauthorized()
            .expectHeader().valueEquals("WWW-Authenticate", "Bearer")
            .expectBody().jsonPath("$.detail").isEqualTo("Log in first: the token is missing or has expired");
        client.get().uri("/incidents/fire-incidents").header("Authorization", "Bearer not-a-token")
            .exchange().expectStatus().isUnauthorized();
        java.time.Duration valid = java.time.Duration.ofMinutes(15);
        for (String rejected : List.of(
                token(OTHER_KEY, ISSUER, "reverde-app", USER, "Mallory", valid, "ADMIN"),        // not signed by the realm
                token(REALM_KEY, ISSUER, "reverde-app", USER, "Old", java.time.Duration.ofMinutes(-5), "OFFICER"), // expired
                token(REALM_KEY, "http://localhost:8180/realms/master", "reverde-app", USER, "M", valid, "ADMIN"), // other realm
                token(REALM_KEY, ISSUER, "another-client", USER, "M", valid, "ADMIN"))) {        // issued to another client
            client.get().uri("/incidents/fire-incidents").header("Authorization", "Bearer " + rejected)
                .exchange().expectStatus().isUnauthorized();
        }
        client.get().uri("/incidents/hello").exchange().expectStatus().isOk();
        client.get().uri("/incidents/v3/api-docs").exchange().expectStatus().isOk();
        // A browser's CORS preflight carries no token and must still pass.
        client.options().uri("/incidents/fire-incidents").header("Origin", "http://localhost:4200")
            .header("Access-Control-Request-Method", "POST").exchange().expectStatus().isOk();
        // The 401 still has CORS headers, so the web app can read it.
        client.get().uri("/incidents/fire-incidents").header("Origin", "http://localhost:4200").exchange()
            .expectStatus().isUnauthorized().expectHeader().valueEquals("Access-Control-Allow-Origin", "http://localhost:4200");
    }

    @Test void aValidTokenPassesTheUserToTheServiceAndOtherRoutesStayOpen() {
        String officer = token("Amira Ben Salah", "default-roles-reverde", "REPORTER", "OFFICER");
        client.get().uri("/incidents/fire-incidents").header("Authorization", "Bearer " + officer).exchange()
            .expectStatus().isOk().expectBody()
            .jsonPath("$.path").isEqualTo("/fire-incidents")
            .jsonPath("$.userId").isEqualTo(USER)
            .jsonPath("$.userName").isEqualTo("Amira+Ben+Salah")
            .jsonPath("$.userRole").isEqualTo("OFFICER");
        // The strongest realm role wins; an account with none of ours gets the fewest rights.
        client.get().uri("/incidents/fire-incidents").header("Authorization", "Bearer " + token("Boss", "REPORTER", "ADMIN"))
            .exchange().expectBody().jsonPath("$.userRole").isEqualTo("ADMIN");
        client.get().uri("/incidents/fire-incidents").header("Authorization", "Bearer " + token("New", "offline_access"))
            .exchange().expectBody().jsonPath("$.userRole").isEqualTo("REPORTER");
        for (String open : List.of("/forests/api/forest-zones", "/fire-risk/hello", "/recovery/hello")) {
            client.get().uri(open).exchange().expectStatus().isOk();
        }
    }

    @Test void fireRiskRoutesNeedALoginButTheirStatusAndDocsDoNot() {
        client.get().uri("/fire-risk/risk-assessments").exchange().expectStatus().isUnauthorized();
        client.post().uri("/fire-risk/weather-records").exchange().expectStatus().isUnauthorized();
        client.get().uri("/fire-risk/risk-assessments").header("Authorization", "Bearer not-a-token")
            .exchange().expectStatus().isUnauthorized();
        client.get().uri("/fire-risk/hello").exchange().expectStatus().isOk();
        client.get().uri("/fire-risk/v3/api-docs").exchange().expectStatus().isOk();
        client.get().uri("/fire-risk/risk-assessments").header("Authorization", "Bearer " + token("Sami", "REPORTER"))
            .exchange().expectStatus().isOk().expectBody()
            .jsonPath("$.path").isEqualTo("/risk-assessments")
            .jsonPath("$.userId").isEqualTo(USER).jsonPath("$.userRole").isEqualTo("REPORTER");
    }

    @Test void volunteerApiNeedsLoginAndPassesTheVolunteerIdentity() {
        client.get().uri("/volunteers/api/activities").exchange().expectStatus().isUnauthorized();
        client.get().uri("/volunteers/api/activities").header("Authorization", "Bearer not-a-token")
            .exchange().expectStatus().isUnauthorized();
        client.get().uri("/volunteers/api/activities").header("Authorization", "Bearer " + token("Tunis Volunteer", "REPORTER", "VOLUNTEER"))
            .header("X-User-Role", "ADMIN").header("X-User-Email", "fake@example.tn")
            .exchange().expectStatus().isOk().expectBody()
            .jsonPath("$.userRole").isEqualTo("VOLUNTEER")
            .jsonPath("$.userEmail").isEqualTo("user%40reverde.tn");
        client.get().uri("/volunteers/hello").exchange().expectStatus().isOk();
    }

    @Test void resourceRoutesNeedALoginButTheirStatusAndDocsDoNot() {
        client.get().uri("/resources/api/equipment").exchange().expectStatus().isUnauthorized();
        client.post().uri("/resources/api/resource-allocations").exchange().expectStatus().isUnauthorized();
        client.get().uri("/resources/api/equipment").header("X-User-Id", "1").header("X-User-Role", "ADMIN")
            .exchange().expectStatus().isUnauthorized();
        client.get().uri("/resources/actuator/health").exchange().expectStatus().isUnauthorized();
        client.get().uri("/resources/api/equipment").header("Authorization", "Bearer " + token("Sami", "REPORTER"))
            .header("X-User-Role", "ADMIN").exchange().expectStatus().isOk().expectBody()
            .jsonPath("$.path").isEqualTo("/api/equipment")
            .jsonPath("$.userId").isEqualTo(USER).jsonPath("$.userRole").isEqualTo("REPORTER");
        for (String open : List.of("/resources/hello", "/resources/v3/api-docs", "/volunteers/hello", "/volunteers/v3/api-docs")) {
            client.get().uri(open).exchange().expectStatus().isOk();
        }
    }

    @Test void analyticsRoutesNeedALoginButTheirStatusAndDocsDoNot() {
        client.get().uri("/analytics/model-info").exchange().expectStatus().isUnauthorized();
        client.post().uri("/analytics/predict/fire-image").exchange().expectStatus().isUnauthorized();
        client.get().uri("/analytics/model-info").header("Authorization", "Bearer " + token("Sami", "REPORTER"))
            .exchange().expectStatus().isOk();
        for (String open : List.of("/analytics/hello", "/analytics/health", "/analytics/openapi.json")) {
            client.get().uri(open).exchange().expectStatus().isOk();
        }
    }

    @Test void clientsCannotSendTheirOwnUserHeaders() {
        String reporter = token("Sami", "REPORTER");
        client.get().uri("/incidents/fire-incidents").header("Authorization", "Bearer " + reporter)
            .header("X-User-Role", "ADMIN").header("X-User-Id", "1").exchange()
            .expectStatus().isOk().expectBody()
            .jsonPath("$.userId").isEqualTo(USER).jsonPath("$.userRole").isEqualTo("REPORTER");
        client.get().uri("/fire-risk/hello").header("X-User-Role", "ADMIN").header("X-User-Id", "1").exchange()
            .expectStatus().isOk().expectBody()
            .jsonPath("$.userId").isEqualTo("null").jsonPath("$.userRole").isEqualTo("null");
    }

    @Test void forestWritesNeedLoginAndRespectForestRoles() {
        client.post().uri("/forests/api/biodiversity-observations").bodyValue("{}").exchange()
            .expectStatus().isUnauthorized();

        String reporter = token("Reporter", "REPORTER");
        client.post().uri("/forests/api/biodiversity-observations").header("Authorization", "Bearer " + reporter)
            .bodyValue("{}").exchange().expectStatus().isOk().expectBody().jsonPath("$.userRole").isEqualTo("REPORTER");
        client.post().uri("/forests/api/forest-zones").header("Authorization", "Bearer " + reporter)
            .bodyValue("{}").exchange().expectStatus().isForbidden();

        String officer = token("Officer", "OFFICER");
        client.post().uri("/forests/api/forest-zones").header("Authorization", "Bearer " + officer)
            .bodyValue("{}").exchange().expectStatus().isOk().expectBody().jsonPath("$.userRole").isEqualTo("OFFICER");

        for (String write : List.of("/forests/api/species", "/forests/api/biodiversity-observations/1/review",
                "/forests/api/v1/forest/admin/jobs/hex-aggregation/run")) {
            client.post().uri(write).bodyValue("{}").exchange().expectStatus().isUnauthorized();
            client.post().uri(write).header("Authorization", "Bearer " + reporter).bodyValue("{}").exchange()
                .expectStatus().isForbidden();
            client.post().uri(write).header("Authorization", "Bearer " + officer).bodyValue("{}").exchange()
                .expectStatus().isOk().expectBody().jsonPath("$.userRole").isEqualTo("OFFICER");
        }
        client.post().uri("/forests/api/v1/forest/admin/jobs").header("Authorization", "Bearer " + token("Admin", "ADMIN"))
            .bodyValue("{}").exchange().expectStatus().isOk().expectBody().jsonPath("$.userRole").isEqualTo("ADMIN");
    }

    @Test void forestGuestsOnlyReadTheMapAndSignedInReadsKeepTheirUser() {
        for (String map : List.of("/forests/api/v1/forest/map/hexes", "/forests/api/v1/forest/meta/layers",
                "/forests/api/forest-zones", "/forests/api/forest-zones/1", "/forests/hello", "/forests/v3/api-docs")) {
            client.get().uri(map).exchange().expectStatus().isOk();
        }
        String reporter = token("Reporter", "REPORTER");
        String officer = token("Officer", "OFFICER");
        for (String read : List.of("/forests/api/biodiversity-observations", "/forests/api/species",
                "/forests/api/species/1", "/forests/api/forest-zones/1/species")) {
            client.get().uri(read).exchange().expectStatus().isUnauthorized();
            client.get().uri(read).header("Authorization", "Bearer " + reporter).exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.userRole").isEqualTo("REPORTER");
        }
        for (String read : List.of("/forests/api/v1/forest/admin/jobs", "/forests/api/forest-zones/1/incidents")) {
            client.get().uri(read).exchange().expectStatus().isUnauthorized();
            client.get().uri(read).header("Authorization", "Bearer " + reporter).exchange().expectStatus().isForbidden();
            for (String token : List.of(officer, token("Admin", "ADMIN"))) {
                client.get().uri(read).header("Authorization", "Bearer " + token).exchange().expectStatus().isOk();
            }
        }
    }

    @Test void keycloakBeingDownIsA503NotALoginError() {
        client.get().uri("/incidents/fire-incidents").header("Authorization", "Bearer keycloak-down").exchange()
            .expectStatus().isEqualTo(503)
            .expectBody().jsonPath("$.detail").isEqualTo("The login server (Keycloak) is unavailable. Start it and try again.");
    }

    @Test void returnsNotFoundForUnknownPublicRoute() {
        client.get().uri("/not-a-service/hello").exchange().expectStatus().isNotFound();
    }

    @Test void returnsServiceUnavailableWhenRegistryHasNoInstance() {
        resourceAvailable = false;
        try {
            client.get().uri("/resources/hello").exchange().expectStatus().isEqualTo(503);
        } finally {
            resourceAvailable = true;
        }
    }

    @TestConfiguration
    static class Registry {
        /** Keycloak's role: checks signatures with the realm's public key, plus the same expiry/realm/client rules. */
        @Bean @org.springframework.context.annotation.Primary
        org.springframework.security.oauth2.jwt.ReactiveJwtDecoder testRealmJwtDecoder(AuthenticationFilter.AuthSettings settings) {
            var decoder = org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder
                .withPublicKey((java.security.interfaces.RSAPublicKey) REALM_KEY.getPublic()).build();
            decoder.setJwtValidator(AuthenticationFilter.validator(settings));
            return token -> token.equals("keycloak-down")
                ? reactor.core.publisher.Mono.error(new org.springframework.security.oauth2.jwt.JwtException("Couldn't retrieve remote JWK set"))
                : decoder.decode(token);
        }

        @Bean ReactiveDiscoveryClient testDiscoveryClient() {
            return new ReactiveDiscoveryClient() {
                public String description() { return "Test registry with two live instances per service"; }
                public Flux<String> getServices() { return Flux.fromIterable(SERVICES.stream().map(name -> name + "-SERVICE").toList()); }
                public Flux<ServiceInstance> getInstances(String serviceId) {
                    if (serviceId.equals("RESOURCE-SERVICE") && !resourceAvailable) return Flux.empty();
                    if (!SERVICES.contains(serviceId.replace("-SERVICE", ""))) return Flux.empty();
                    if (serviceId.equals("INCIDENT-SERVICE") && incidentCopyStopped) {
                        return Flux.just(new DefaultServiceInstance("one", serviceId, "127.0.0.1", FIRST.getAddress().getPort(), false),
                            new DefaultServiceInstance("stopped", serviceId, "127.0.0.1", CLOSED_PORT, false));
                    }
                    return Flux.just(new DefaultServiceInstance("one", serviceId, "127.0.0.1", FIRST.getAddress().getPort(), false),
                        new DefaultServiceInstance("two", serviceId, "127.0.0.1", SECOND.getAddress().getPort(), false));
                }
            };
        }
    }
}

