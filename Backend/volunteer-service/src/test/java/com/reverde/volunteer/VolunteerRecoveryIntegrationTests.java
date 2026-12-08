package com.reverde.volunteer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.reverde.volunteer.client.RecoveryProjectClient;
import com.reverde.volunteer.event.RecoveryProjectCreatedListener;
import com.reverde.volunteer.event.VolunteerEvents.RecoveryProjectCreated;
import com.reverde.volunteer.event.VolunteerEvents.VolunteerRegistered;
import com.reverde.volunteer.exception.DependencyUnavailableException;
import com.reverde.volunteer.exception.DomainNotFoundException;
import com.reverde.volunteer.repository.ActivityRepository;
import com.reverde.volunteer.service.RecoveryProjectRefService;

/**
 * volunteer-service side of the contract with recovery-service. recovery-service itself is replaced by a mock
 * of RecoveryProjectClient (its HTTP contract is covered by RecoveryProjectClientTest).
 */
@SpringBootTest(properties = "eureka.client.enabled=false")
@AutoConfigureMockMvc
@RecordApplicationEvents
class VolunteerRecoveryIntegrationTests {
    static final UUID PROJECT = UUID.fromString("28012ae7-6c30-499e-b32c-a9f43f8df673");

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired ActivityRepository activities;
    @Autowired RecoveryProjectRefService projectRefs;
    @Autowired ApplicationEvents events;
    @MockBean RecoveryProjectClient recoveryProjects;

    private JsonNode createActivity(UUID project, String name) throws Exception {
        String body = "{\"recoveryProjectId\":" + (project == null ? "null" : "\"" + project + "\"")
            + ",\"name\":\"" + name + "\",\"date\":\"2026-12-20\"}";
        String response = mvc.perform(post("/api/activities").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return json.readTree(response);
    }

    @Test void activityLinkedToAnExistingProjectIsCreatedWithItsUuid() throws Exception {
        JsonNode activity = createActivity(PROJECT, "Tabarka planting day");
        assertThat(activity.get("recoveryProjectId").asText()).isEqualTo(PROJECT.toString());
        verify(recoveryProjects).assertProjectExists(PROJECT);
        mvc.perform(get("/api/activities").param("recoveryProjectId", PROJECT.toString()))
            .andExpect(status().isOk()).andExpect(jsonPath("$[?(@.name=='Tabarka planting day')]").exists());
    }

    @Test void unknownProjectAnswers404AndSavesNothing() throws Exception {
        UUID unknown = UUID.randomUUID();
        doThrow(new DomainNotFoundException("Recovery project " + unknown + " was not found."))
            .when(recoveryProjects).assertProjectExists(unknown);
        long before = activities.count();
        mvc.perform(post("/api/activities").contentType(MediaType.APPLICATION_JSON)
                .content("{\"recoveryProjectId\":\"" + unknown + "\",\"name\":\"Ghost\",\"date\":\"2026-12-20\"}"))
            .andExpect(status().isNotFound()).andExpect(jsonPath("$.detail").value("Recovery project " + unknown + " was not found."));
        assertThat(activities.count()).isEqualTo(before);
    }

    @Test void recoveryServiceDownAnswers503AndSavesNothing() throws Exception {
        UUID project = UUID.randomUUID();
        doThrow(new DependencyUnavailableException("recovery-service is unavailable", null))
            .when(recoveryProjects).assertProjectExists(project);
        long before = activities.count();
        mvc.perform(post("/api/activities").contentType(MediaType.APPLICATION_JSON)
                .content("{\"recoveryProjectId\":\"" + project + "\",\"name\":\"Offline\",\"date\":\"2026-12-20\"}"))
            .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.title").value("Dependency unavailable"));
        assertThat(activities.count()).isEqualTo(before);
    }

    @Test void updateChecksTheNewProjectAgain() throws Exception {
        JsonNode activity = createActivity(null, "Unlinked survey");
        UUID unknown = UUID.randomUUID();
        doThrow(new DomainNotFoundException("Recovery project " + unknown + " was not found."))
            .when(recoveryProjects).assertProjectExists(unknown);
        mvc.perform(put("/api/activities/" + activity.get("id").asLong()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"recoveryProjectId\":\"" + unknown + "\",\"name\":\"Unlinked survey\",\"date\":\"2026-12-20\"}"))
            .andExpect(status().isNotFound());
        assertThat(activities.findById(activity.get("id").asLong()).orElseThrow().getRecoveryProjectId()).isNull();
    }

    @Test void nonUuidProjectIdIsRejectedAs400() throws Exception {
        mvc.perform(post("/api/activities").contentType(MediaType.APPLICATION_JSON)
                .content("{\"recoveryProjectId\":45,\"name\":\"Old id\",\"date\":\"2026-12-20\"}"))
            .andExpect(status().isBadRequest());
        mvc.perform(get("/api/activities").param("recoveryProjectId", "45")).andExpect(status().isBadRequest());
    }

    @Test void registrationOnAProjectActivityAnnouncesVolunteerRegistered() throws Exception {
        long activityId = createActivity(PROJECT, "Registration event day").get("id").asLong();
        String volunteer = mvc.perform(post("/api/volunteers").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Sami Event\",\"email\":\"sami.event@example.tn\",\"availability\":\"AVAILABLE\"}"))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long volunteerId = json.readTree(volunteer).get("id").asLong();
        String registration = mvc.perform(post("/api/registrations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"volunteerId\":" + volunteerId + ",\"activityId\":" + activityId + "}"))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.recoveryProjectId").value(PROJECT.toString()))
            .andReturn().getResponse().getContentAsString();

        VolunteerRegistered event = events.stream(VolunteerRegistered.class).findFirst().orElseThrow();
        assertThat(event.type()).isEqualTo("VolunteerRegistered");
        assertThat(event.registrationId()).isEqualTo(json.readTree(registration).get("id").asLong());
        assertThat(event.volunteerId()).isEqualTo(volunteerId);
        assertThat(event.activityId()).isEqualTo(activityId);
        assertThat(event.recoveryProjectId()).isEqualTo(PROJECT);
    }

    @Test void registrationOnAnActivityWithoutProjectAnnouncesNothing() throws Exception {
        long activityId = createActivity(null, "No project day").get("id").asLong();
        long volunteerId = json.readTree(mvc.perform(post("/api/volunteers").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Lina Quiet\",\"email\":\"lina.quiet@example.tn\",\"availability\":\"LIMITED\"}"))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asLong();
        mvc.perform(post("/api/registrations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"volunteerId\":" + volunteerId + ",\"activityId\":" + activityId + "}"))
            .andExpect(status().isCreated());
        assertThat(events.stream(VolunteerRegistered.class)).isEmpty();
    }

    @Test void recoveryProjectCreatedIsStoredOnceAndListed() throws Exception {
        UUID project = UUID.randomUUID();
        RecoveryProjectCreated event = new RecoveryProjectCreated(UUID.randomUUID().toString(), "RecoveryProjectCreated",
            Instant.parse("2026-12-08T10:00:00Z"), project, "INC-7", "Kroumirie replanting");
        assertThat(projectRefs.record(event)).isTrue();
        assertThat(projectRefs.record(event)).isFalse();
        mvc.perform(get("/api/recovery-projects")).andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.id=='" + project + "')].name").value("Kroumirie replanting"))
            .andExpect(jsonPath("$[?(@.id=='" + project + "')].incidentId").value("INC-7"));
    }

    @Test void invalidRecoveryProjectCreatedGoesToTheDeadLetterQueue() {
        RecoveryProjectCreatedListener listener = new RecoveryProjectCreatedListener(projectRefs);
        RecoveryProjectCreated noProject = new RecoveryProjectCreated("e-1", "RecoveryProjectCreated", Instant.now(), null, null, "x");
        assertThatThrownBy(() -> listener.onRecoveryProjectCreated(noProject)).isInstanceOf(AmqpRejectAndDontRequeueException.class);
        assertThatThrownBy(() -> listener.onRecoveryProjectCreated(null)).isInstanceOf(AmqpRejectAndDontRequeueException.class);
    }

    @Test void eventJsonMatchesTheContract() throws Exception {
        JsonNode sent = json.valueToTree(VolunteerRegistered.of(58L, 3L, 12L, PROJECT));
        assertThat(sent.get("type").asText()).isEqualTo("VolunteerRegistered");
        assertThat(sent.get("recoveryProjectId").asText()).isEqualTo(PROJECT.toString());
        assertThat(sent.get("occurredAt").isTextual()).as("ISO-8601 date").isTrue();
        assertThat(sent.fieldNames()).toIterable().containsExactlyInAnyOrder(
            "eventId", "type", "occurredAt", "registrationId", "volunteerId", "activityId", "recoveryProjectId");

        RecoveryProjectCreated received = json.readValue("{\"eventId\":\"ev-1\",\"type\":\"RecoveryProjectCreated\","
            + "\"occurredAt\":\"2026-11-10T09:00:00Z\",\"recoveryProjectId\":\"" + PROJECT + "\",\"incidentId\":\"6\","
            + "\"name\":\"Tabarka\",\"futureField\":true}", RecoveryProjectCreated.class);
        assertThat(received.recoveryProjectId()).isEqualTo(PROJECT);
        assertThat(received.name()).isEqualTo("Tabarka");
    }
}
