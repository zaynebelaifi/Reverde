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
}
