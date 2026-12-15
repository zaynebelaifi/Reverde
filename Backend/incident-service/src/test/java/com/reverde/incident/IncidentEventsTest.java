package com.reverde.incident;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.reverde.incident.client.ForestClient;
import com.reverde.incident.client.ForestZoneResponse;
import com.reverde.incident.event.IncidentVerified;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Asynchronous communication: verifying an incident publishes IncidentVerified on RabbitMQ (reverde.events,
 * incident.verified), only after the change is saved. Not @Transactional: the event waits for a real commit.
 */
@SpringBootTest(properties = {"eureka.client.enabled=false", "reverde.events.enabled=true"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class IncidentEventsTest {
    @MockBean ForestClient forests;
    @MockBean RabbitTemplate rabbit;

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired com.reverde.incident.repository.FireIncidentRepository incidents;
    @Autowired com.reverde.incident.repository.IncidentEventRepository history;

    /** These tests really commit (other tests roll back): leave the shared test database empty again. */
    @org.junit.jupiter.api.AfterEach
    void removeCommittedIncidents() {
        history.deleteAll();
        incidents.deleteAll();
    }

    private static final String OFFICER_ID = "6f1c2d3e-4b5a-4c7d-8e9f-0a1b2c3d4e5f";

    @BeforeEach
    void existingZones() {
        reset(rabbit);
        when(forests.getZone(anyLong())).thenAnswer(call ->
            new ForestZoneResponse(call.getArgument(0), "Test forest", "Test", 36.8, 8.7));
    }

    private static MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request, String id, String name, String role) {
        return request.header("X-User-Id", id).header("X-User-Name", name).header("X-User-Role", role);
    }

    private long report(long zone) throws Exception {
        String body = mvc.perform(as(post("/fire-incidents"), "reporter-1", "Sami", "REPORTER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"forestZoneId\":" + zone + ",\"fireDate\":\"2026-11-01\",\"latitude\":36.8,\"longitude\":8.7}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("id").asLong();
    }

    private org.springframework.test.web.servlet.ResultActions setStatus(long id, String status) throws Exception {
        return mvc.perform(as(patch("/fire-incidents/" + id + "/status"), OFFICER_ID, "Officer Amine", "OFFICER")
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"" + status + "\"}"));
    }

    @Test void verifyingPublishesOneEventWithTheIncidentAndTheOfficer() throws Exception {
        long id = report(7);
        verify(rabbit, never()).convertAndSend(anyString(), anyString(), any(Object.class)); // reporting sends nothing

        setStatus(id, "VERIFIED").andExpect(status().isOk());

        ArgumentCaptor<IncidentVerified> sent = ArgumentCaptor.forClass(IncidentVerified.class);
        verify(rabbit).convertAndSend(eq("reverde.events"), eq("incident.verified"), sent.capture());
        IncidentVerified event = sent.getValue();
        assertThat(event.type()).isEqualTo("IncidentVerified");
        assertThat(event.eventId()).isNotBlank();
        assertThat(event.occurredAt()).isNotNull();
        assertThat(event.incidentId()).isEqualTo(id);
        assertThat(event.forestZoneId()).isEqualTo(7L);
        assertThat(event.fireDate()).isEqualTo(LocalDate.of(2026, 11, 1));
        assertThat(event.latitude()).isEqualTo(36.8);
        assertThat(event.verifiedById()).isEqualTo(OFFICER_ID);
        assertThat(event.verifiedByName()).isEqualTo("Officer Amine");
    }

    @Test void repeatingClosingAndRefusedChangesSendNothingMore() throws Exception {
        long id = report(3);
        setStatus(id, "CLOSED").andExpect(status().isConflict()); // REPORTED -> CLOSED is refused: rolled back, no event
        verify(rabbit, never()).convertAndSend(anyString(), anyString(), any(Object.class));

        setStatus(id, "VERIFIED").andExpect(status().isOk());
        setStatus(id, "VERIFIED").andExpect(status().isOk()); // same status again: nothing changes, nothing sent
        setStatus(id, "CLOSED").andExpect(status().isOk());   // closing is not this event
        verify(rabbit, times(1)).convertAndSend(eq("reverde.events"), eq("incident.verified"), any(IncidentVerified.class));
    }

    @Test void rabbitMqDownDoesNotUndoTheVerification() throws Exception {
        long id = report(4);
        doThrow(new AmqpConnectException(new java.net.ConnectException("Connection refused")))
                .when(rabbit).convertAndSend(anyString(), anyString(), any(Object.class));

        setStatus(id, "VERIFIED").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("VERIFIED"));
        mvc.perform(as(get("/fire-incidents/" + id), OFFICER_ID, "Officer Amine", "OFFICER"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("VERIFIED"));
    }

    @Test void theEventIsPlainJsonForOtherServices() throws Exception {
        IncidentVerified event = new IncidentVerified("e-1", "IncidentVerified", java.time.Instant.parse("2026-12-15T10:00:00Z"),
                12L, 3L, LocalDate.of(2026, 11, 1), 36.8, 8.7, OFFICER_ID, "Officer Amine");
        String text = json.writeValueAsString(event);
        assertThat(json.readTree(text).get("incidentId").asLong()).isEqualTo(12);
        assertThat(json.readTree(text).get("fireDate").asText()).isEqualTo("2026-11-01");
        assertThat(json.readTree(text).get("occurredAt").asText()).isEqualTo("2026-12-15T10:00:00Z");
    }
}
