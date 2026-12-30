package com.reverde.volunteer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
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
import org.springframework.context.annotation.Import;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.reverde.volunteer.client.RecoveryProjectClient;
import com.reverde.volunteer.client.KeycloakAdminClient;
import com.reverde.volunteer.event.RecoveryProjectCreatedListener;
import com.reverde.volunteer.event.VolunteerEvents.RecoveryProjectCreated;
import com.reverde.volunteer.event.VolunteerEvents.VolunteerRegistered;
import com.reverde.volunteer.exception.DependencyUnavailableException;
import com.reverde.volunteer.exception.DomainNotFoundException;
import com.reverde.volunteer.repository.ActivityRepository;
import com.reverde.volunteer.repository.RegistrationRepository;
import com.reverde.volunteer.service.RecoveryProjectRefService;

/**
 * volunteer-service side of the contract with recovery-service. recovery-service itself is replaced by a mock
 * of RecoveryProjectClient (its HTTP contract is covered by RecoveryProjectClientTest).
 */
@SpringBootTest(properties = "eureka.client.enabled=false")
@AutoConfigureMockMvc
@RecordApplicationEvents
@Import(VolunteerTestIdentity.class)
class VolunteerRecoveryIntegrationTests {
    static final UUID PROJECT = UUID.fromString("28012ae7-6c30-499e-b32c-a9f43f8df673");

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired ActivityRepository activities;
    @Autowired RegistrationRepository registrations;
    @Autowired RecoveryProjectRefService projectRefs;
    @Autowired ApplicationEvents events;
    @MockBean RecoveryProjectClient recoveryProjects;
    @MockBean KeycloakAdminClient keycloak;

    private JsonNode createActivity(UUID project, String name) throws Exception {
        return createActivity(project, name, 20);
    }
    private JsonNode createActivity(UUID project, String name, int capacity) throws Exception {
        String body = "{\"recoveryProjectId\":" + (project == null ? "null" : "\"" + project + "\"")
            + ",\"name\":\"" + name + "\",\"date\":\"2026-12-20\",\"location\":\"Tabarka forest\",\"capacity\":" + capacity + "}";
        String response = mvc.perform(post("/api/activities").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return json.readTree(response);
    }

    private long createVolunteer(String name, String email) throws Exception {
        String body = "{\"name\":\"" + name + "\",\"email\":\"" + email + "\",\"availability\":\"AVAILABLE\"}";
        return json.readTree(mvc.perform(post("/api/volunteers").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asLong();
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

    @Test void enrollmentReportsPlacesAndRejectsDuplicateOrFullActivity() throws Exception {
        long activityId = createActivity(null, "Capacity limited planting", 1).get("id").asLong();
        long first = createVolunteer("First Volunteer", "first-capacity@example.tn");
        long second = createVolunteer("Second Volunteer", "second-capacity@example.tn");
        mvc.perform(post("/api/registrations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"volunteerId\":" + first + ",\"activityId\":" + activityId + "}"))
            .andExpect(status().isCreated());
        mvc.perform(post("/api/registrations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"volunteerId\":" + first + ",\"activityId\":" + activityId + "}"))
            .andExpect(status().isConflict());
        mvc.perform(post("/api/registrations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"volunteerId\":" + second + ",\"activityId\":" + activityId + "}"))
            .andExpect(status().isConflict()).andExpect(jsonPath("$.detail").value("This activity is full. No places remain."));
        mvc.perform(get("/api/activities/" + activityId)).andExpect(status().isOk())
            .andExpect(jsonPath("$.location").value("Tabarka forest"))
            .andExpect(jsonPath("$.capacity").value(1)).andExpect(jsonPath("$.enrolledCount").value(1))
            .andExpect(jsonPath("$.remainingPlaces").value(0));
    }

    @Test void concurrentEnrollmentsCannotOverbookTheLastPlace() throws Exception {
        long activityId = createActivity(null, "Last place field day", 1).get("id").asLong();
        long first = createVolunteer("Race First", "race-first@example.tn");
        long second = createVolunteer("Race Second", "race-second@example.tn");
        var ready = new java.util.concurrent.CountDownLatch(2);
        var start = new java.util.concurrent.CountDownLatch(1);
        var pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            var one = pool.submit(() -> concurrentRegister(ready, start, first, activityId));
            var two = pool.submit(() -> concurrentRegister(ready, start, second, activityId));
            ready.await(); start.countDown();
            int firstStatus = one.get(); int secondStatus = two.get();
            assertThat(List.of(firstStatus, secondStatus)).containsExactlyInAnyOrder(201, 409);
            assertThat(registrationsFor(activityId)).isEqualTo(1);
        } finally { pool.shutdownNow(); }
    }

    private int concurrentRegister(java.util.concurrent.CountDownLatch ready, java.util.concurrent.CountDownLatch start,
            long volunteerId, long activityId) throws Exception {
        ready.countDown(); start.await();
        return mvc.perform(post("/api/registrations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"volunteerId\":" + volunteerId + ",\"activityId\":" + activityId + "}"))
            .andReturn().getResponse().getStatus();
    }
    private long registrationsFor(long activityId) { return registrations.countByActivity_Id(activityId); }

    @Test void reporterCanJoinAndThenManageOnlyTheirOwnEnrollments() throws Exception {
        long activityId = createActivity(PROJECT, "Volunteer portal planting", 1).get("id").asLong();
        String signup = "{\"availability\":\"LIMITED\"}";
        String joined = mvc.perform(post("/api/volunteers/me").header("X-User-Id", "kc-self-1")
                .header("X-User-Name", "Portal Volunteer").header("X-User-Email", "portal-volunteer@example.tn")
                .header("X-User-Role", "REPORTER").contentType(MediaType.APPLICATION_JSON).content(signup))
            .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Portal Volunteer"))
            .andExpect(jsonPath("$.availability").value("LIMITED"))
            .andReturn().getResponse().getContentAsString();
        verify(keycloak).grantVolunteerRole("kc-self-1");

        mvc.perform(post("/api/registrations/me").header("X-User-Id", "kc-self-1").header("X-User-Role", "VOLUNTEER")
                .contentType(MediaType.APPLICATION_JSON).content("{\"activityId\":" + activityId + "}"))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.volunteerName").value("Portal Volunteer"));
        mvc.perform(get("/api/registrations/me").header("X-User-Id", "kc-self-1").header("X-User-Role", "VOLUNTEER"))
            .andExpect(status().isOk()).andExpect(jsonPath("$[0].activityId").value(activityId));
        mvc.perform(delete("/api/registrations/me/1").header("X-User-Id", "kc-other").header("X-User-Role", "VOLUNTEER"))
            .andExpect(status().isNotFound());
        var ownRegistration = registrations.findAll().stream().filter(r -> r.getActivity().getId().equals(activityId)).findFirst().orElseThrow();
        mvc.perform(delete("/api/registrations/me/" + ownRegistration.getId()).header("X-User-Id", "kc-self-1")
                .header("X-User-Role", "VOLUNTEER"))
            .andExpect(status().isNoContent());
        mvc.perform(get("/api/activities/" + activityId)).andExpect(status().isOk())
            .andExpect(jsonPath("$.remainingPlaces").value(1));

        String repeated = mvc.perform(post("/api/volunteers/me").header("X-User-Id", "kc-self-1")
                .header("X-User-Name", "Portal Volunteer").header("X-User-Email", "portal-volunteer@example.tn")
                .header("X-User-Role", "VOLUNTEER").contentType(MediaType.APPLICATION_JSON).content(signup))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(json.readTree(repeated).get("id").asLong()).isEqualTo(json.readTree(joined).get("id").asLong());
        verify(keycloak, times(2)).grantVolunteerRole("kc-self-1");
    }

    @Test void volunteersCannotUseOfficerManagementEndpoints() throws Exception {
        mvc.perform(get("/api/volunteers").header("X-User-Id", "kc-volunteer")
                .header("X-User-Role", "VOLUNTEER"))
            .andExpect(status().isForbidden());
        mvc.perform(post("/api/activities").header("X-User-Id", "kc-volunteer")
                .header("X-User-Role", "VOLUNTEER").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Not allowed\",\"date\":\"2026-12-20\",\"location\":\"Tabarka\",\"capacity\":10}"))
            .andExpect(status().isForbidden());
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
