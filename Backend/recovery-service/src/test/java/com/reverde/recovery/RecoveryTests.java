package com.reverde.recovery;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"eureka.client.enabled=false", "reverde.events.enabled=false"})
@AutoConfigureMockMvc(addFilters = false)
class RecoveryTests {
    @Autowired MockMvc mockMvc;

    @Test void helloIsUp() throws Exception {
        mockMvc.perform(get("/hello")).andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UP"))
            .andExpect(jsonPath("$.service").value("recovery-service"))
            .andExpect(jsonPath("$.port").isNumber());
    }

    @org.springframework.beans.factory.annotation.Autowired
    com.reverde.recovery.service.IncidentNotificationService notificationService;

    @org.springframework.beans.factory.annotation.Autowired
    com.reverde.recovery.repository.IncidentNotificationRepository notificationRepository;

    @Test void incidentVerifiedNotificationIsStoredOnceAndVisibleThroughApi() throws Exception {
        notificationRepository.deleteAll();
        var event = new com.reverde.recovery.event.IncidentVerifiedEvent(
            "test-incident-event-1", "IncidentVerified", java.time.Instant.parse("2026-12-19T17:00:00Z"),
            42L, 7L, java.time.LocalDate.of(2026, 12, 18), 36.8, 9.1, "officer-1", "Officer");
        notificationService.receive(event);
        notificationService.receive(event);

        org.assertj.core.api.Assertions.assertThat(notificationRepository.count()).isEqualTo(1);
        mockMvc.perform(get("/notifications/incidents"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].incidentId").value(42))
            .andExpect(jsonPath("$[0].forestZoneId").value(7))
            .andExpect(jsonPath("$[0].verifiedByName").value("Officer"));
    }

    @Test void documentsTypedResponsesAndGatewayServer() throws Exception {
        mockMvc.perform(get("/v3/api-docs")
                .header("X-Forwarded-Host", "localhost:18080")
                .header("X-Forwarded-Proto", "http")
                .header("X-Forwarded-Prefix", "/recovery"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.paths['/hello'].get.summary").isNotEmpty())
            .andExpect(jsonPath("$.components.schemas.ServiceIdentity.properties.port.type").value("integer"))
            .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"));
    }
}
