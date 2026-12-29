package com.reverde.incident;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.ActiveProfiles;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "eureka.client.enabled=false")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class IncidentTests {
    @Autowired MockMvc mockMvc;

    @Test void incidentCollectionIsAvailable() throws Exception {
        mockMvc.perform(get("/fire-incidents")).andExpect(status().isOk())
            .andExpect(content().json("[]"));
    }

    @Test void connectivityCheckStillWorksAlongsideCrud() throws Exception {
        mockMvc.perform(get("/hello")).andExpect(status().isOk())
            .andExpect(jsonPath("$.instance").isNotEmpty())
            .andExpect(jsonPath("$.service").value("incident-service"))
            .andExpect(jsonPath("$.status").value("UP"))
            .andExpect(jsonPath("$.port").isNumber());
    }

    @Test void documentsTypedResponsesAndGatewayServer() throws Exception {
        mockMvc.perform(get("/v3/api-docs")
                .header("X-Forwarded-Host", "localhost:18080")
                .header("X-Forwarded-Proto", "http")
                .header("X-Forwarded-Prefix", "/incidents"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.paths['/fire-incidents'].get.summary").isNotEmpty())
            .andExpect(jsonPath("$.components.schemas.FireIncident.properties.id.type").value("integer"))
            .andExpect(jsonPath("$.paths['/hello'].get.summary").isNotEmpty())
            .andExpect(jsonPath("$.components.schemas.ServiceIdentity.properties.port.type").value("integer"))
            .andExpect(jsonPath("$.servers[0].url").value("http://localhost:18080/incidents"));
    }

    @Test void documentsTheBearerTokenAndErrorCodes() throws Exception {
        String patch = "$.paths['/fire-incidents/{id}/status'].patch.responses";
        mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
            .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
            .andExpect(jsonPath("$.security[0].bearerAuth").exists())
            .andExpect(jsonPath("$.paths['/hello'].get.security").isEmpty())
            .andExpect(jsonPath("$.paths['/hello'].get.responses['401']").doesNotExist())
            .andExpect(jsonPath(patch + "['200'].content['*/*'].schema.$ref").value("#/components/schemas/FireIncident"))
            .andExpect(jsonPath(patch + "['400']").exists())
            .andExpect(jsonPath(patch + "['401']").exists())
            .andExpect(jsonPath(patch + "['403']").exists())
            .andExpect(jsonPath(patch + "['404']").exists())
            .andExpect(jsonPath(patch + "['409'].content['application/problem+json'].schema.$ref")
                .value("#/components/schemas/ProblemDetail"))
            .andExpect(jsonPath("$.components.schemas.ProblemDetail.properties.detail").exists())
            .andExpect(jsonPath("$.paths['/fire-incidents'].post.responses['201']").exists())
            .andExpect(jsonPath("$.paths['/fire-incidents/{id}'].delete.responses['204']").exists());
    }

    @Test void swaggerDescribesEveryEndpointParameterAndField() throws Exception {
        String json = mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        var api = new com.fasterxml.jackson.databind.ObjectMapper().readTree(json);
        java.util.List<String> missing = new java.util.ArrayList<>();
        int endpoints = 0;
        for (var path : api.get("paths").properties()) {
            for (var operation : path.getValue().properties()) {
                endpoints++;
                String name = operation.getKey() + " " + path.getKey();
                if (operation.getValue().path("summary").asText().isBlank()
                        || operation.getValue().path("description").asText().isBlank()) missing.add(name);
                operation.getValue().path("parameters").forEach(parameter -> {
                    if (parameter.path("description").asText().isBlank()) missing.add(name + " " + parameter.path("name").asText());
                });
            }
        }
        for (var schema : api.at("/components/schemas").properties()) {
            if (schema.getKey().equals("ProblemDetail")) continue;
            for (var field : schema.getValue().path("properties").properties()) {
                if (field.getValue().path("description").asText().isBlank() && !field.getValue().has("$ref"))
                    missing.add(schema.getKey() + "." + field.getKey());
            }
        }
        org.junit.jupiter.api.Assertions.assertEquals(java.util.List.of(), missing);
        org.junit.jupiter.api.Assertions.assertEquals(26, endpoints);
    }
}
