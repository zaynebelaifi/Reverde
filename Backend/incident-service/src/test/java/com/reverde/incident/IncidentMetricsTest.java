package com.reverde.incident;

import com.reverde.incident.entity.FireIncident;
import com.reverde.incident.entity.IncidentStatus;
import com.reverde.incident.repository.FireIncidentRepository;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "management.endpoints.web.exposure.include=prometheus")
@AutoConfigureMockMvc
@AutoConfigureObservability(tracing = false)
@ActiveProfiles("test")
@Transactional
class IncidentMetricsTest {
    @Autowired MockMvc mockMvc;
    @Autowired FireIncidentRepository incidents;

    @Test
    void publishesIncidentsByStatusAndHttpRequests() throws Exception {
        long verified = incidents.countByStatus(IncidentStatus.VERIFIED);
        FireIncident incident = new FireIncident(1L, LocalDate.of(2026, 7, 1), 36.8, 8.7);
        incident.setStatus(IncidentStatus.VERIFIED);
        incidents.saveAndFlush(incident);
        mockMvc.perform(get("/hello")).andExpect(status().isOk());

        String metrics = mockMvc.perform(get("/actuator/prometheus")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(metrics).containsPattern("reverde_incidents\\{[^}]*status=\"VERIFIED\"[^}]*} " + (verified + 1) + "\\.0");
        assertThat(metrics).containsPattern("http_server_requests_seconds_count\\{[^}]*uri=\"/hello\"");
    }
}
