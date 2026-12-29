package com.reverde.forestbiodiversity;

import com.reverde.forestbiodiversity.domain.ForestZone;
import com.reverde.forestbiodiversity.repository.ForestZoneRepository;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ForestIncidentCommunicationTest {
    static final AtomicInteger upstreamStatus = new AtomicInteger(200);
    static final AtomicInteger calls = new AtomicInteger();
    static final AtomicReference<String> upstreamBody = new AtomicReference<>();
    static final AtomicReference<String> path = new AtomicReference<>();
    static final AtomicReference<String> token = new AtomicReference<>();
    static final HttpServer provider = startProvider();
    @Autowired MockMvc mvc;
    @Autowired ForestZoneRepository zones;
    long zoneId;

    static HttpServer startProvider() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", exchange -> {
                calls.incrementAndGet(); path.set(exchange.getRequestURI().toString());
                token.set(exchange.getRequestHeaders().getFirst("Authorization"));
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
        upstreamStatus.set(200); calls.set(0); path.set(null); token.set(null);
        zoneId = zones.saveAndFlush(new ForestZone("Communication test", "Test", 36.0, 9.0)).getId();
        upstreamBody.set("[{\"id\":31,\"status\":\"VERIFIED\",\"forestZoneId\":" + zoneId + "}]");
    }
    @AfterAll static void stopProvider() { provider.stop(0); }

    @Test void swaggerExposesTheIncidentViews() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
            .andExpect(jsonPath("$.paths['/api/forest-zones/{zoneId}/incidents'].get").exists())
            .andExpect(jsonPath("$.paths['/api/forest-zones/{zoneId}/incidents/{incidentId}'].get").exists());
    }

    @Test void zoneHistoryUsesFeignAndForwardsFilters() throws Exception {
        mvc.perform(get("/api/forest-zones/" + zoneId + "/incidents?status=VERIFIED"))
            .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(31))
            .andExpect(jsonPath("$[0].forestZoneId").value(zoneId));
        assertThat(path.get()).isEqualTo("/api/incidents?forestZoneId=" + zoneId + "&status=VERIFIED");
        upstreamBody.set("[]");
        mvc.perform(get("/api/forest-zones/" + zoneId + "/incidents"))
            .andExpect(status().isOk()).andExpect(content().json("[]"));
    }

    @Test void forwardsTheUserTokenAndReportsRefusals() throws Exception {
        String url = "/api/forest-zones/" + zoneId + "/incidents";
        mvc.perform(get(url).header("Authorization", "Bearer officer-token")).andExpect(status().isOk());
        assertThat(token.get()).isEqualTo("Bearer officer-token");
        mvc.perform(get(url)).andExpect(status().isOk());
        assertThat(token.get()).isNull();
        for (int refused : new int[]{401, 403}) {
            upstreamStatus.set(refused);
            mvc.perform(get(url)).andExpect(status().is(refused));
        }
    }

    @Test void basicZoneReadDoesNotCallIncidentAndInvalidRequestsStayLocal() throws Exception {
        upstreamStatus.set(503);
        mvc.perform(get("/api/forest-zones/" + zoneId)).andExpect(status().isOk());
        mvc.perform(get("/api/forest-zones/99999999/incidents")).andExpect(status().isNotFound());
        mvc.perform(get("/api/forest-zones/" + zoneId + "/incidents?status=BAD")).andExpect(status().isBadRequest());
        assertThat(calls.get()).isZero();
    }

    @Test void directLookupEnforcesZoneOwnershipAndExplainsDependencyErrors() throws Exception {
        upstreamBody.set("{\"id\":31,\"status\":\"REPORTED\",\"forestZoneId\":" + zoneId + "}");
        String url = "/api/forest-zones/" + zoneId + "/incidents/31";
        mvc.perform(get(url)).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REPORTED"));
        assertThat(path.get()).isEqualTo("/api/incidents/31");
        upstreamBody.set("{\"id\":31,\"status\":\"VERIFIED\",\"forestZoneId\":99999999}");
        mvc.perform(get(url)).andExpect(status().isNotFound());
        upstreamBody.set("{\"id\":31}");
        mvc.perform(get(url)).andExpect(status().isBadGateway());
        upstreamBody.set("not json");
        mvc.perform(get(url)).andExpect(status().isBadGateway());
        for (int remote : new int[]{404, 503}) {
            upstreamStatus.set(remote);
            mvc.perform(get(url)).andExpect(status().is(remote)).andExpect(jsonPath("$.detail").isNotEmpty());
        }
    }

    @Test void historyRejectsInvalidProviderData() throws Exception {
        for (String body : new String[]{"null", "[null]", "[{\"id\":31,\"status\":\"BAD\",\"forestZoneId\":" + zoneId + "}]"}) {
            upstreamBody.set(body);
            mvc.perform(get("/api/forest-zones/" + zoneId + "/incidents")).andExpect(status().isBadGateway());
        }
    }
}
