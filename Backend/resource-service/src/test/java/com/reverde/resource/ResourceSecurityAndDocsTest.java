package com.reverde.resource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Who may call the API, the Problem Details of refused calls, the OpenAPI description and the metrics. */
@SpringBootTest(properties = "management.endpoints.web.exposure.include=prometheus")
@AutoConfigureMockMvc
@AutoConfigureObservability(tracing = false)
class ResourceSecurityAndDocsTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    private static MockHttpServletRequestBuilder as(String role, MockHttpServletRequestBuilder request) {
        return request.header("X-User-Id", "kc-1").header("X-User-Role", role).contentType(MediaType.APPLICATION_JSON);
    }

    @Test
    void withoutAnIdentityEveryApiCallIs401() throws Exception {
        mvc.perform(get("/api/equipment")).andExpect(status().isUnauthorized())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401));
        mvc.perform(delete("/api/resource-allocations/1")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/equipment/export").accept("application/pdf")).andExpect(status().isUnauthorized());
        mvc.perform(get("/hello")).andExpect(status().isOk());
    }

    @Test
    void reportersAndVolunteersReadButCannotWrite() throws Exception {
        for (String role : new String[] {"REPORTER", "VOLUNTEER"}) {
            mvc.perform(as(role, get("/api/equipment/stats"))).andExpect(status().isOk());
            mvc.perform(as(role, get("/api/equipment/export"))).andExpect(status().isOk());
            // Refused before validation: an invalid body still answers 403, not 400.
            mvc.perform(as(role, post("/api/resource-allocations")).content("{}")).andExpect(status().isForbidden())
                    .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.detail").value("This action needs an officer or administrator account."));
            mvc.perform(as(role, patch("/api/equipment/1/stock")).content("{\"delta\":1}")).andExpect(status().isForbidden());
            mvc.perform(as(role, delete("/api/resource-categories/1"))).andExpect(status().isForbidden());
        }
        mvc.perform(as("ADMIN", post("/api/resource-allocations")).content("{}")).andExpect(status().isBadRequest());
    }

    @Test
    void wrongRequestsAreProblemDetailsNotServerErrors() throws Exception {
        mvc.perform(as("OFFICER", get("/api/equipment").param("sort", "string"))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Cannot sort by 'string'"));
        mvc.perform(as("OFFICER", patch("/api/equipment"))).andExpect(status().isMethodNotAllowed())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        mvc.perform(as("OFFICER", get("/api/nothing-here"))).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void everyOperationDocumentsItsStatusCodesAndTheBearerToken() throws Exception {
        JsonNode api = json.readTree(mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        assertThat(api.at("/components/securitySchemes/bearerAuth/scheme").asText()).isEqualTo("bearer");
        assertThat(api.at("/components/schemas/ProblemDetail").isObject()).isTrue();
        api.get("paths").fields().forEachRemaining(path -> {
            if (!path.getKey().startsWith("/api/")) return;
            path.getValue().fields().forEachRemaining(operation -> {
                String name = operation.getKey() + " " + path.getKey();
                JsonNode responses = operation.getValue().get("responses");
                assertThat(responses.at("/401/content/application~1problem+json/schema/$ref").asText()).as(name).endsWith("ProblemDetail");
                assertThat(responses.has("403")).as(name).isEqualTo(!operation.getKey().equals("get"));
                assertThat(responses.has("204") || responses.has("201") || responses.has("200")).as(name).isTrue();
                if (!responses.has("204")) {
                    JsonNode success = responses.has("201") ? responses.get("201") : responses.get("200");
                    assertThat(success.path("content").elements().next().path("schema").isEmpty()).as(name + " schema").isFalse();
                }
            });
        });
        JsonNode allocate = api.at("/paths/~1api~1resource-allocations/post/responses");
        assertThat(allocate.fieldNames()).toIterable()
                .containsExactlyInAnyOrder("201", "400", "401", "403", "404", "409", "503");
    }

    @Test
    void publishesInventoryMetrics() throws Exception {
        String metrics = mvc.perform(get("/actuator/prometheus")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(metrics).containsPattern("reverde_equipment_units\\{[^}]*state=\"available\"[^}]*} [1-9]")
                .containsPattern("reverde_equipment_units\\{[^}]*state=\"allocated\"").contains("reverde_equipment_low_stock");
    }
}
