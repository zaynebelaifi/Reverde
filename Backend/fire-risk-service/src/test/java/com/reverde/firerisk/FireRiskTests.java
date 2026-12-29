package com.reverde.firerisk;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "eureka.client.enabled=false",
        "spring.datasource.url=jdbc:h2:mem:fire_risk_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password="
})
@AutoConfigureMockMvc
class FireRiskTests {
    @Autowired MockMvc mockMvc;

    @Test void helloIsUp() throws Exception {
        mockMvc.perform(get("/hello")).andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UP"))
            .andExpect(jsonPath("$.service").value("fire-risk-service"))
            .andExpect(jsonPath("$.port").isNumber());
    }

    @Test void documentsTypedResponsesAndGatewayServer() throws Exception {
        mockMvc.perform(get("/v3/api-docs")
                .header("X-Forwarded-Host", "localhost:18080")
                .header("X-Forwarded-Proto", "http")
                .header("X-Forwarded-Prefix", "/fire-risk"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.paths['/hello'].get.summary").isNotEmpty())
            .andExpect(jsonPath("$.components.schemas.ServiceIdentity.properties.port.type").value("integer"))
            .andExpect(jsonPath("$.servers[0].url").value("http://localhost:18080/fire-risk"));
    }

    @Test void swaggerDescribesEveryEndpointWithItsErrorsAndSecurity() throws Exception {
        String json = mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
            .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
            .andExpect(jsonPath("$.paths['/weather-records/{id}'].delete.responses['409']").exists())
            .andExpect(jsonPath("$.components.schemas.WeatherRecordRequest.properties.recordedAtNotInTheFuture").doesNotExist())
            .andReturn().getResponse().getContentAsString();
        int endpoints = 0;
        for (var path : new ObjectMapper().readTree(json).get("paths").properties()) {
            for (var operation : path.getValue()) {
                endpoints++;
                assertThat(operation.path("summary").asText()).as(path.getKey()).isNotBlank();
                if (!path.getKey().equals("/hello")) assertThat(operation.path("responses").has("401")).as(path.getKey()).isTrue();
            }
        }
        assertThat(endpoints).isEqualTo(18);
    }
}
