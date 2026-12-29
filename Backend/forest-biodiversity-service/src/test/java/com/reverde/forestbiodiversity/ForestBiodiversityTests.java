package com.reverde.forestbiodiversity;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.mockito.ArgumentCaptor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.reverde.forestbiodiversity.domain.ForestZone;
import com.reverde.forestbiodiversity.domain.Species;
import com.reverde.forestbiodiversity.repository.ForestZoneRepository;
import com.reverde.forestbiodiversity.repository.SpeciesRepository;
import com.reverde.forestbiodiversity.event.BiodiversityObservationApproved;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "eureka.client.enabled=false")
@AutoConfigureMockMvc
class ForestBiodiversityTests {
    @Autowired MockMvc mockMvc;
    @Autowired ForestZoneRepository zones;
    @Autowired SpeciesRepository species;
    @Autowired ObjectMapper objectMapper;
    @MockBean RabbitTemplate rabbit;

    @Test void helloIsUp() throws Exception {
        mockMvc.perform(get("/hello")).andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UP"))
            .andExpect(jsonPath("$.service").value("forest-biodiversity-service"))
            .andExpect(jsonPath("$.port").isNumber());
    }

    @Test void documentsTypedResponsesAndGatewayServer() throws Exception {
        mockMvc.perform(get("/v3/api-docs")
                .header("X-Forwarded-Host", "localhost:18080")
                .header("X-Forwarded-Proto", "http")
                .header("X-Forwarded-Prefix", "/forests"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.paths['/hello'].get.summary").isNotEmpty())
            .andExpect(jsonPath("$.paths['/api/forest-zones'].get").exists())
            .andExpect(jsonPath("$.paths['/api/forest-zones/{id}'].get").exists())
            .andExpect(jsonPath("$.paths['/api/forest-zones/{zoneId}/incidents'].get").exists())
            .andExpect(jsonPath("$.paths['/api/forest-zones/{zoneId}/incidents/{incidentId}'].get").exists())
            .andExpect(jsonPath("$.components.schemas.ServiceIdentity.properties.port.type").value("integer"))
            .andExpect(jsonPath("$.servers[0].url").value("http://localhost:18080/forests"));
    }

    @Test void servesTheRealTunisiaBoundaryDataset() throws Exception {
        mockMvc.perform(get("/api/v1/forest/map/boundaries"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.type").value("FeatureCollection"))
            .andExpect(jsonPath("$.features.length()").value(24))
            .andExpect(jsonPath("$.features[0].geometry.type").value("Polygon"))
            .andExpect(jsonPath("$.source").isNotEmpty());
    }

    @Test void exposesFireHotspotStatusWithoutFabricatingRecords() throws Exception {
        mockMvc.perform(get("/api/v1/forest/map/fire-hotspots"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.source").value("NASA FIRMS"))
            .andExpect(jsonPath("$.status").value("unavailable"))
            .andExpect(jsonPath("$.records").isArray())
            .andExpect(jsonPath("$.records").isEmpty());
    }

    @Test void exposesTheZoneListContractConsumedByIncidentAndFireRisk() throws Exception {
        ForestZone zone = zones.saveAndFlush(new ForestZone("Ichkeul", "Bizerte", 37.16, 9.67));

        mockMvc.perform(get("/api/forest-zones"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.id == " + zone.getId() + ")]").isNotEmpty());
    }

    @Test void multipleUserZonesAndSpeciesHaveUniqueSourceIds() throws Exception {
        String zone = "{\"name\":\"First zone\",\"governorate\":\"Jendouba\",\"latitude\":36.7,\"longitude\":8.7}";
        String secondZone = "{\"name\":\"Second zone\",\"governorate\":\"Jendouba\",\"latitude\":36.8,\"longitude\":8.8}";
        mockMvc.perform(post("/api/forest-zones")
                .header("X-User-Id", "officer-1").header("X-User-Role", "OFFICER")
                .contentType(APPLICATION_JSON).content(zone))
            .andExpect(status().isCreated());
        mockMvc.perform(post("/api/forest-zones")
                .header("X-User-Id", "officer-1").header("X-User-Role", "OFFICER")
                .contentType(APPLICATION_JSON).content(secondZone))
            .andExpect(status().isCreated());

        String species = "{\"commonName\":\"Atlas cedar\",\"scientificName\":\"Cedrus atlantica\",\"type\":\"Tree\"}";
        String secondSpecies = "{\"commonName\":\"Holm oak\",\"scientificName\":\"Quercus ilex\",\"type\":\"Tree\"}";
        mockMvc.perform(post("/api/species")
                .header("X-User-Id", "officer-1").header("X-User-Role", "OFFICER")
                .contentType(APPLICATION_JSON).content(species))
            .andExpect(status().isCreated());
        mockMvc.perform(post("/api/species")
                .header("X-User-Id", "officer-1").header("X-User-Role", "OFFICER")
                .contentType(APPLICATION_JSON).content(secondSpecies))
            .andExpect(status().isCreated());
    }

    @Test void exposesTheSingleZoneContractAndReturns404ForUnknownZones() throws Exception {
        ForestZone zone = zones.saveAndFlush(new ForestZone("Bou Hedma", "Gafsa", 34.49, 9.67));

        mockMvc.perform(get("/api/forest-zones/" + zone.getId()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(zone.getId()))
            .andExpect(jsonPath("$.name").value("Bou Hedma"))
            .andExpect(jsonPath("$.governorate").value("Gafsa"))
            .andExpect(jsonPath("$.latitude").value(34.49))
            .andExpect(jsonPath("$.longitude").value(9.67));

        mockMvc.perform(get("/api/forest-zones/99999999"))
            .andExpect(status().isNotFound());
    }

    @Test void onlyOfficersAndAdminsManageForestDataAndJobs() throws Exception {
        for (String path : java.util.List.of("/api/forest-zones", "/api/species", "/api/biodiversity-observations/1/review",
                "/api/v1/forest/admin/jobs/unknown/run")) {
            mockMvc.perform(post(path).contentType(APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
            mockMvc.perform(post(path).header("X-User-Id", "reporter-1").header("X-User-Role", "REPORTER")
                .contentType(APPLICATION_JSON).content("{}")).andExpect(status().isForbidden());
        }
        mockMvc.perform(get("/api/v1/forest/admin/jobs")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/forest/admin/jobs").header("X-User-Id", "reporter-1")
            .header("X-User-Role", "REPORTER")).andExpect(status().isForbidden());
        for (String role : java.util.List.of("OFFICER", "ADMIN")) {
            // Allowed through to the controller, which refuses the unknown job name.
            mockMvc.perform(post("/api/v1/forest/admin/jobs/unknown/run")
                .header("X-User-Id", "user-1").header("X-User-Role", role)).andExpect(status().isBadRequest());
        }
    }

    @Test void observationsStayPrivateUntilApprovedAndReviewersCanModerateThem() throws Exception {
        ForestZone zone = zones.saveAndFlush(new ForestZone("Jebel Zaghouan", "Zaghouan", 36.35, 10.15));
        Species tree = species.saveAndFlush(new Species("Aleppo pine", "Pinus halepensis", "Tree"));
        String observation = """
            {"forestZoneId":%d,"speciesId":%d,"observedAt":"2026-12-01T10:15:30","notes":"Field sighting"}
            """.formatted(zone.getId(), tree.getId());

        MvcResult created = mockMvc.perform(post("/api/biodiversity-observations")
                .header("X-User-Id", "reporter-1")
                .header("X-User-Role", "REPORTER")
                .contentType(APPLICATION_JSON)
                .content(observation))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.submittedBy").value("reporter-1"))
            .andExpect(jsonPath("$.reviewStatus").value("PENDING"))
            .andReturn();
        long observationId = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/biodiversity-observations")
                .header("X-User-Id", "reporter-2")
                .header("X-User-Role", "REPORTER"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.submittedBy == 'reporter-1')]").isEmpty());

        mockMvc.perform(get("/api/biodiversity-observations")
                .header("X-User-Id", "reporter-1")
                .header("X-User-Role", "REPORTER"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.submittedBy == 'reporter-1')].reviewStatus").value("PENDING"));

        mockMvc.perform(post("/api/biodiversity-observations/{id}/review", observationId)
                .header("X-User-Id", "officer-1")
                .header("X-User-Name", "Officer One")
                .header("X-User-Role", "OFFICER")
                .contentType(APPLICATION_JSON)
                .content("{\"status\":\"APPROVED\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.reviewStatus").value("APPROVED"));

        ArgumentCaptor<BiodiversityObservationApproved> event = ArgumentCaptor.forClass(BiodiversityObservationApproved.class);
        verify(rabbit).convertAndSend(eq("reverde.events"), eq("forest.observation.approved"), event.capture());
        assertThat(event.getValue().type()).isEqualTo("BiodiversityObservationApproved");
        assertThat(event.getValue().eventId()).isNotBlank();
        assertThat(event.getValue().observationId()).isEqualTo(observationId);
        assertThat(event.getValue().reviewedById()).isEqualTo("officer-1");

        doThrow(new org.springframework.amqp.AmqpConnectException(
            new java.net.ConnectException("RabbitMQ unavailable")))
            .when(rabbit).convertAndSend(anyString(), anyString(), any(Object.class));

        String secondObservation = """
            {"forestZoneId":%d,"speciesId":%d,"observedAt":"2026-12-01T11:15:30","notes":"Second sighting"}
            """.formatted(zone.getId(), tree.getId());
        MvcResult secondCreated = mockMvc.perform(post("/api/biodiversity-observations")
                .header("X-User-Id", "reporter-1").header("X-User-Role", "REPORTER")
                .contentType(APPLICATION_JSON).content(secondObservation))
            .andExpect(status().isCreated()).andReturn();
        long secondId = objectMapper.readTree(secondCreated.getResponse().getContentAsString()).get("id").asLong();
        mockMvc.perform(post("/api/biodiversity-observations/{id}/review", secondId)
                .header("X-User-Id", "officer-1")
                .header("X-User-Role", "OFFICER")
                .contentType(APPLICATION_JSON).content("{\"status\":\"APPROVED\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.reviewStatus").value("APPROVED"));

        mockMvc.perform(get("/api/biodiversity-observations"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.submittedBy == 'reporter-1')].reviewStatus").value(org.hamcrest.Matchers.hasItem("APPROVED")));
    }
}
