package com.reverde.volunteer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.reverde.volunteer.client.KeycloakAdminClient;
import java.net.URI;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Who may call the API, the Problem Details of refused calls, the OpenAPI description and the metrics. */
@SpringBootTest(properties = "management.endpoints.web.exposure.include=prometheus")
@AutoConfigureMockMvc
@AutoConfigureObservability(tracing = false)
class VolunteerSecurityAndDocsTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @MockBean KeycloakAdminClient keycloak;

    private static MockHttpServletRequestBuilder as(String user, String role, MockHttpServletRequestBuilder request) {
        return request.header("X-User-Id", user).header("X-User-Name", user).header("X-User-Email", user + "@example.tn")
            .header("X-User-Role", role).contentType(MediaType.APPLICATION_JSON);
    }
    private JsonNode body(MockHttpServletRequestBuilder request) throws Exception {
        return json.readTree(mvc.perform(request).andExpect(status().is2xxSuccessful()).andReturn().getResponse().getContentAsString());
    }

    @Test void refusedCallsAnswerProblemDetails() throws Exception {
        mvc.perform(get("/api/activities")).andExpect(status().isUnauthorized())
            .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON)).andExpect(jsonPath("$.status").value(401));
        mvc.perform(as("kc-9", "REPORTER", get("/api/volunteers"))).andExpect(status().isForbidden())
            .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.detail").value("This action needs an officer or administrator account."));
        mvc.perform(as("kc-9", "OFFICER", patch("/api/activities"))).andExpect(status().isMethodNotAllowed())
            .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test void locationOfARegistrationCanBeReadByItsOwnerAndOfficersOnly() throws Exception {
        long activity = body(as("officer", "OFFICER", post("/api/activities"))
            .content("{\"name\":\"Location check\",\"date\":\"2027-02-14\"}")).get("id").asLong();
        body(as("kc-loc", "REPORTER", post("/api/volunteers/me")).content("{\"availability\":\"AVAILABLE\"}"));
        String location = mvc.perform(as("kc-loc", "VOLUNTEER", post("/api/registrations/me")).content("{\"activityId\":" + activity + "}"))
            .andExpect(status().isCreated()).andReturn().getResponse().getHeader("Location");
        String own = URI.create(location).getPath();
        long id = body(as("kc-loc", "VOLUNTEER", get(own))).get("id").asLong();
        mvc.perform(as("kc-else", "VOLUNTEER", get(own))).andExpect(status().isNotFound());
        mvc.perform(as("officer", "OFFICER", get("/api/registrations/" + id))).andExpect(status().isOk())
            .andExpect(jsonPath("$.activityId").value(activity));
        mvc.perform(as("kc-loc", "VOLUNTEER", get("/api/registrations/" + id))).andExpect(status().isForbidden());
        mvc.perform(as("officer", "OFFICER", get("/api/registrations/999999"))).andExpect(status().isNotFound());
    }

    @Test void everyOperationDocumentsItsStatusCodesAndTheBearerToken() throws Exception {
        JsonNode api = body(get("/v3/api-docs"));
        assertThat(api.at("/components/securitySchemes/bearerAuth/scheme").asText()).isEqualTo("bearer");
        assertThat(api.at("/components/schemas/ActivityRequest/properties/location/example").asText()).isNotBlank();
        api.get("paths").fields().forEachRemaining(path -> {
            if (!path.getKey().startsWith("/api/")) return;
            path.getValue().fields().forEachRemaining(operation -> {
                String name = operation.getKey() + " " + path.getKey();
                JsonNode responses = operation.getValue().get("responses");
                assertThat(responses.at("/401/content/application~1problem+json/schema/$ref").asText()).as(name).endsWith("ProblemDetail");
                assertThat(responses.has("204") || responses.has("201") || responses.has("200")).as(name).isTrue();
                if (!responses.has("204")) {
                    JsonNode success = responses.has("201") ? responses.get("201") : responses.get("200");
                    assertThat(success.path("content").elements().next().path("schema").isEmpty()).as(name + " schema").isFalse();
                }
            });
        });
        assertThat(api.at("/paths/~1api~1activities/post/responses").fieldNames()).toIterable()
            .containsExactlyInAnyOrder("201", "400", "401", "403", "404", "503");
    }

    @Test void publishesVolunteerMetrics() throws Exception {
        String metrics = mvc.perform(get("/actuator/prometheus")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(metrics).contains("reverde_volunteers{", "reverde_activities{", "reverde_registrations{");
    }
}
