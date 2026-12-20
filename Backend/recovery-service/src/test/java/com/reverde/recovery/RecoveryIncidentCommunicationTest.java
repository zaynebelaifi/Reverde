package com.reverde.recovery;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.reverde.recovery.repository.OutboxEventRepository;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import com.reverde.recovery.repository.RecoveryProjectRepository;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "reverde.events.enabled=false")
@AutoConfigureMockMvc(addFilters = false)
@Transactional
class RecoveryIncidentCommunicationTest {
    static final AtomicInteger upstreamStatus = new AtomicInteger(200);
    static final AtomicInteger calls = new AtomicInteger();
    static final AtomicReference<String> upstreamBody = new AtomicReference<>();
    static final AtomicReference<String> path = new AtomicReference<>();
    static final HttpServer provider = startProvider();
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired RecoveryProjectRepository projects;
    @Autowired OutboxEventRepository outbox;
    @MockBean com.reverde.recovery.client.ServiceTokenProvider tokens;
    static final String REQUEST = """
        {"incidentId":"31","forestZoneId":"7","name":"Restore forest",
         "plannedStartDate":"2026-01-01","targetCompletionDate":"2027-01-01"}
        """;

    static HttpServer startProvider() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", exchange -> {
                calls.incrementAndGet(); path.set(exchange.getRequestURI().toString());
                byte[] body = upstreamBody.get().getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(upstreamStatus.get(), body.length);
                try (var output = exchange.getResponseBody()) { output.write(body); }
            });
            server.start(); return server;
        } catch (java.io.IOException ex) { throw new IllegalStateException(ex); }
    }

    @DynamicPropertySource static void discovery(DynamicPropertyRegistry properties) {
        properties.add("spring.cloud.discovery.client.simple.instances.incident-service[0].uri",
            () -> "http://127.0.0.1:" + provider.getAddress().getPort());
    }

    @BeforeEach void resetProvider() {
        Jwt jwt = Jwt.withTokenValue("test").header("alg", "RS256").subject("test-officer").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
        org.mockito.Mockito.when(tokens.token()).thenReturn("test-token");
        upstreamStatus.set(200); calls.set(0); path.set(null);
        upstreamBody.set("{\"id\":31,\"status\":\"VERIFIED\",\"forestZoneId\":7}");
    }
    @AfterEach void clearSecurity() { SecurityContextHolder.clearContext(); }
    @AfterAll static void stopProvider() { provider.stop(0); }

    @Test void swaggerExposesRecoveryDependencyAndAssessmentRoute() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
            .andExpect(jsonPath("$.paths['/projects/{projectId}/damage-assessments'].get").exists())
            .andExpect(jsonPath("$.paths['/projects/{projectId}/incident-context'].get").exists())
            .andExpect(jsonPath("$.paths['/projects'].post.description").value(org.hamcrest.Matchers.containsString("VERIFIED")));
    }

    @Test void verifiedIncidentAllowsSaveAndAssessmentsAreFetchedForItsProject() throws Exception {
        String body = mvc.perform(post("/projects").contentType(MediaType.APPLICATION_JSON).content(REQUEST))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.incidentId").value("31"))
            .andExpect(jsonPath("$.forestZoneId").value("7")).andReturn().getResponse().getContentAsString();
        String projectId = json.readTree(body).get("id").asText();
        assertThat(path.get()).isEqualTo("/api/incidents/31");
        var event = outbox.findAll().stream().filter(e -> e.getPayload().contains(projectId)).findFirst().orElseThrow();
        assertThat(event.getEventType()).isEqualTo("RecoveryProjectCreated");
        assertThat(event.getRoutingKey()).isEqualTo("recovery.project.created");
        assertThat(json.readTree(event.getPayload()).get("incidentId").asText()).isEqualTo("31");
        upstreamBody.set("[{\"id\":5,\"incidentId\":31,\"burnedAreaHa\":2.5,\"severity\":\"HIGH\",\"notes\":\"Field review\"}]");
        mvc.perform(get("/projects/" + projectId + "/damage-assessments"))
            .andExpect(status().isOk()).andExpect(jsonPath("$[0].burnedAreaHa").value(2.5));
        assertThat(path.get()).isEqualTo("/api/incidents/31/damage-assessments");
        mvc.perform(get("/projects/" + projectId + "/incident-assessments"))
            .andExpect(status().isOk()).andExpect(jsonPath("$[0].burnedAreaHa").value(2.5));
        assertThat(path.get()).isEqualTo("/api/incidents/31/damage-assessments");
        upstreamBody.set("[]");
        mvc.perform(get("/projects/" + projectId + "/damage-assessments"))
            .andExpect(status().isOk()).andExpect(content().json("[]"));
        upstreamBody.set("[{\"id\":5,\"incidentId\":99,\"burnedAreaHa\":2.5,\"severity\":\"HIGH\"}]");
        mvc.perform(get("/projects/" + projectId + "/damage-assessments")).andExpect(status().isBadGateway());
        upstreamStatus.set(503);
        int before = calls.get();
        mvc.perform(get("/projects/" + projectId)).andExpect(status().isOk());
        mvc.perform(get("/projects")).andExpect(status().isOk());
        assertThat(calls.get()).isEqualTo(before);
        mvc.perform(get("/projects/" + projectId + "/damage-assessments")).andExpect(status().isServiceUnavailable());
    }

    @Test void reportedClosedAndWrongZoneIncidentsCannotCreateProjects() throws Exception {
        long before = projects.count();
        long outboxBefore = outbox.count();
        for (String status : new String[]{"REPORTED", "CLOSED"}) {
            upstreamBody.set("{\"id\":31,\"status\":\"" + status + "\",\"forestZoneId\":7}");
            mvc.perform(post("/projects").contentType(MediaType.APPLICATION_JSON).content(REQUEST))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.detail").isNotEmpty());
        }
        upstreamBody.set("{\"id\":31,\"status\":\"VERIFIED\",\"forestZoneId\":8}");
        mvc.perform(post("/projects").contentType(MediaType.APPLICATION_JSON).content(REQUEST))
            .andExpect(status().isConflict());
        assertThat(projects.count()).isEqualTo(before);
        assertThat(outbox.count()).isEqualTo(outboxBefore);
    }

    @Test void providerFailuresAndInvalidResponsesNeverSaveProjects() throws Exception {
        long before = projects.count();
        long outboxBefore = outbox.count();
        for (int remote : new int[]{404, 503}) {
            upstreamStatus.set(remote);
            mvc.perform(post("/projects").contentType(MediaType.APPLICATION_JSON).content(REQUEST))
                .andExpect(status().is(remote));
        }
        upstreamStatus.set(200);
        for (String body : new String[]{"{\"id\":31}", "not json", "null", "{\"id\":99,\"status\":\"VERIFIED\",\"forestZoneId\":7}"}) {
            upstreamBody.set(body);
            mvc.perform(post("/projects").contentType(MediaType.APPLICATION_JSON).content(REQUEST))
                .andExpect(status().isBadGateway());
        }
        assertThat(projects.count()).isEqualTo(before);
        assertThat(outbox.count()).isEqualTo(outboxBefore);
    }

    @Test void invalidLocalInputDoesNotCallIncident() throws Exception {
        for (String id : new String[]{"abc", "0", "-1"}) {
            mvc.perform(post("/projects").contentType(MediaType.APPLICATION_JSON).content(REQUEST.replace("\"31\"", "\"" + id + "\"")))
                .andExpect(status().isBadRequest());
        }
        mvc.perform(post("/projects").contentType(MediaType.APPLICATION_JSON).content(REQUEST.replace("2027-01-01", "2025-01-01")))
            .andExpect(status().isBadRequest());
        assertThat(calls.get()).isZero();
    }

    @Test void recoveryGetsNamedForestAndFireCoordinatesOnlyThroughIncident() throws Exception {
        String body = mvc.perform(post("/projects").contentType(MediaType.APPLICATION_JSON).content(REQUEST))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String projectId = json.readTree(body).get("id").asText();
        String url = "/projects/" + projectId + "/incident-context";
        String context = "{\"id\":31,\"status\":\"CLOSED\",\"forestZoneId\":7,\"forestZoneName\":\"Ain Draham\",\"fireDate\":\"2026-01-01\",\"latitude\":36,\"longitude\":9}";
        upstreamBody.set(context);
        mvc.perform(get(url)).andExpect(status().isOk()).andExpect(jsonPath("$.forestZoneName").value("Ain Draham"))
            .andExpect(jsonPath("$.latitude").value(36)).andExpect(jsonPath("$.status").value("CLOSED"));
        assertThat(path.get()).isEqualTo("/api/incidents/31/context");
        upstreamBody.set(context.replace("\"forestZoneId\":7", "\"forestZoneId\":8"));
        mvc.perform(get(url)).andExpect(status().isConflict());
        upstreamBody.set(context.replace("Ain Draham", ""));
        mvc.perform(get(url)).andExpect(status().isBadGateway());
        upstreamBody.set(context.replace("\"latitude\":36", "\"latitude\":99"));
        mvc.perform(get(url)).andExpect(status().isBadGateway());
        for (int remote : new int[]{404, 502, 503}) {
            upstreamStatus.set(remote);
            mvc.perform(get(url)).andExpect(status().is(remote));
        }
        int before = calls.get();
        mvc.perform(get("/projects/" + projectId)).andExpect(status().isOk());
        assertThat(calls.get()).isEqualTo(before);
    }
}
