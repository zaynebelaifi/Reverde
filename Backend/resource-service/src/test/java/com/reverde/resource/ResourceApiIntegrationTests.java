package com.reverde.resource;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** End-to-end tests of the REST API on H2, with the Flyway schema and demo data. Each test is rolled back. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(ResourceTestIdentity.class)
class ResourceApiIntegrationTests {

    /** A recovery project id (UUID, as in recovery-service). The remote check is off here: see RecoveryProjectClientTest. */
    static final String PROJECT = "3f2b7c1e-8a4d-4f6b-9c2e-1d5a7b9e0c11";

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper json;

    // ---------- documentation and gateway prefix ----------

    @Test
    void documentsBusinessEndpointsBehindTheGatewayPrefix() throws Exception {
        mvc.perform(get("/v3/api-docs")
                        .header("X-Forwarded-Host", "localhost:18080")
                        .header("X-Forwarded-Proto", "http")
                        .header("X-Forwarded-Prefix", "/resources"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.servers[0].url").value("http://localhost:18080/resources"))
                .andExpect(jsonPath("$.paths['/api/equipment'].get").exists())
                .andExpect(jsonPath("$.paths['/api/resource-allocations'].post").exists())
                .andExpect(jsonPath("$.paths['/api/resource-categories'].get").exists());
    }

    @Test
    void locationHeaderPointsToTheGateway() throws Exception {
        mvc.perform(post("/api/resource-categories").contentType(MediaType.APPLICATION_JSON)
                        .header("X-Forwarded-Host", "localhost:18080")
                        .header("X-Forwarded-Proto", "http")
                        .header("X-Forwarded-Prefix", "/resources")
                        .content("{\"name\":\"Gateway check\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location",
                        containsString("http://localhost:18080/resources/api/resource-categories/")));
    }

    // ---------- categories ----------

    @Test
    void listsSeededCategories() throws Exception {
        mvc.perform(get("/api/resource-categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$[*].name", hasItem("Fire suppression")));
    }

    @Test
    void createsCategoryAndRejectsDuplicateName() throws Exception {
        String body = "{\"name\":\"Medical kits\",\"description\":\"First aid\"}";
        mvc.perform(post("/api/resource-categories").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/resource-categories/")))
                .andExpect(jsonPath("$.equipmentCount").value(0));

        mvc.perform(post("/api/resource-categories").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"medical KITS\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void refusesToDeleteCategoryThatContainsEquipment() throws Exception {
        long categoryId = createCategory("Temporary");
        createEquipment(categoryId, 5, 1, "GOOD");
        mvc.perform(delete("/api/resource-categories/{id}", categoryId)).andExpect(status().isConflict());
    }

    // ---------- equipment ----------

    @Test
    void validatesEquipmentRequest() throws Exception {
        mvc.perform(post("/api/equipment").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"quantity\":-1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation failed"))
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.quantity").exists())
                .andExpect(jsonPath("$.errors.categoryId").exists());
    }

    @Test
    void returns404ForUnknownEquipment() throws Exception {
        mvc.perform(get("/api/equipment/{id}", 999_999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void searchesEquipmentWithFiltersAndPagination() throws Exception {
        mvc.perform(get("/api/equipment").param("name", "pump").param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Portable water pump"))
                .andExpect(jsonPath("$.page.size").value(5));

        mvc.perform(get("/api/equipment").param("condition", "OUT_OF_SERVICE"))
                .andExpect(jsonPath("$.page.totalElements").value(1));
    }

    @Test
    void crudOnEquipment() throws Exception {
        long categoryId = createCategory("Lighting");
        long id = createEquipment(categoryId, 10, 2, "NEW");

        mvc.perform(put("/api/equipment/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content(equipmentJson(categoryId, "Head torch", 7, 2, "GOOD")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Head torch"))
                .andExpect(jsonPath("$.quantity").value(7));

        mvc.perform(delete("/api/equipment/{id}", id)).andExpect(status().isNoContent());
        mvc.perform(get("/api/equipment/{id}", id)).andExpect(status().isNotFound());
    }

    @Test
    void adjustsStockAndFlagsLowStock() throws Exception {
        long id = createEquipment(createCategory("Batteries"), 10, 4, "NEW");

        mvc.perform(patch("/api/equipment/{id}/stock", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"delta\":-7,\"reason\":\"Damaged\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(3))
                .andExpect(jsonPath("$.lowStock").value(true));

        mvc.perform(patch("/api/equipment/{id}/stock", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"delta\":-50}"))
                .andExpect(status().isConflict());

        mvc.perform(get("/api/equipment/low-stock"))
                .andExpect(jsonPath("$[*].id", hasItem((int) id)));
    }

    @Test
    void reportsInventoryStatistics() throws Exception {
        mvc.perform(get("/api/equipment/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.equipmentItems").value(11))
                .andExpect(jsonPath("$.activeAllocations").value(2))
                .andExpect(jsonPath("$.allocatedUnits").value(23))
                .andExpect(jsonPath("$.lowStockItems", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.byCondition.OUT_OF_SERVICE").value(1));
    }

    // ---------- allocations ----------

    @Test
    void allocatesEquipmentAndReservesStock() throws Exception {
        long equipmentId = createEquipment(createCategory("Pumps"), 10, 2, "GOOD");

        mvc.perform(post("/api/resource-allocations").contentType(MediaType.APPLICATION_JSON)
                        .content(allocationJson(equipmentId, PROJECT, 3)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/resource-allocations/")))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.recoveryProjectId").value(PROJECT))
                .andExpect(jsonPath("$.allocatedOn").exists());

        mvc.perform(get("/api/equipment/{id}", equipmentId)).andExpect(jsonPath("$.quantity").value(7));
        mvc.perform(get("/api/resource-allocations").param("recoveryProjectId", PROJECT).param("status", "ACTIVE"))
                .andExpect(jsonPath("$.content[*].equipmentId", hasItem((int) equipmentId)));
    }

    @Test
    void rejectsAllocationAboveAvailableStock() throws Exception {
        long equipmentId = createEquipment(createCategory("Tanks"), 2, 0, "GOOD");

        mvc.perform(post("/api/resource-allocations").contentType(MediaType.APPLICATION_JSON)
                        .content(allocationJson(equipmentId, PROJECT, 3)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Insufficient stock"))
                .andExpect(jsonPath("$.available").value(2))
                .andExpect(jsonPath("$.requested").value(3));
    }

    @Test
    void rejectsAllocationOfUnusableEquipment() throws Exception {
        long equipmentId = createEquipment(createCategory("Broken"), 5, 0, "OUT_OF_SERVICE");
        mvc.perform(post("/api/resource-allocations").contentType(MediaType.APPLICATION_JSON)
                        .content(allocationJson(equipmentId, PROJECT, 1)))
                .andExpect(status().isConflict());
    }

    @Test
    void rejectsAllocationOfUnknownEquipment() throws Exception {
        mvc.perform(post("/api/resource-allocations").contentType(MediaType.APPLICATION_JSON)
                        .content(allocationJson(999_999, PROJECT, 1)))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateReturnCancelAndDeleteLifecycle() throws Exception {
        long equipmentId = createEquipment(createCategory("Shovels"), 10, 0, "GOOD");
        long allocationId = allocate(equipmentId, 4);

        // update: 4 -> 6 units reserves 2 more
        mvc.perform(put("/api/resource-allocations/{id}", allocationId).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recoveryProjectId\":\"" + PROJECT + "\",\"quantity\":6,\"allocatedOn\":\"2026-12-01\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(6));
        mvc.perform(get("/api/equipment/{id}", equipmentId)).andExpect(jsonPath("$.quantity").value(4));

        // an ACTIVE allocation cannot be deleted
        mvc.perform(delete("/api/resource-allocations/{id}", allocationId)).andExpect(status().isConflict());

        // return: units go back to stock
        mvc.perform(post("/api/resource-allocations/{id}/return", allocationId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RETURNED"))
                .andExpect(jsonPath("$.returnedOn").exists());
        mvc.perform(get("/api/equipment/{id}", equipmentId)).andExpect(jsonPath("$.quantity").value(10));

        // a closed allocation cannot be cancelled, but can be deleted
        mvc.perform(post("/api/resource-allocations/{id}/cancel", allocationId)).andExpect(status().isConflict());
        mvc.perform(delete("/api/resource-allocations/{id}", allocationId)).andExpect(status().isNoContent());

        // cancel restores stock too
        long second = allocate(equipmentId, 10);
        mvc.perform(get("/api/equipment/{id}", equipmentId)).andExpect(jsonPath("$.quantity").value(0));
        mvc.perform(post("/api/resource-allocations/{id}/cancel", second))
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        mvc.perform(get("/api/equipment/{id}", equipmentId)).andExpect(jsonPath("$.quantity").value(10));
    }

    @Test
    void refusesToDeleteEquipmentWithAllocationHistory() throws Exception {
        long equipmentId = createEquipment(createCategory("Radios"), 3, 0, "GOOD");
        allocate(equipmentId, 1);
        mvc.perform(delete("/api/equipment/{id}", equipmentId)).andExpect(status().isConflict());
        mvc.perform(get("/api/equipment/{id}/allocations", equipmentId))
                .andExpect(jsonPath("$.page.totalElements").value(1));
    }

    // ---------- helpers ----------

    private long createCategory(String name) throws Exception {
        String response = mvc.perform(post("/api/resource-categories").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return id(response);
    }

    private long createEquipment(long categoryId, int quantity, int minimum, String condition) throws Exception {
        String response = mvc.perform(post("/api/equipment").contentType(MediaType.APPLICATION_JSON)
                        .content(equipmentJson(categoryId, "Test item", quantity, minimum, condition)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return id(response);
    }

    private long allocate(long equipmentId, int quantity) throws Exception {
        String response = mvc.perform(post("/api/resource-allocations").contentType(MediaType.APPLICATION_JSON)
                        .content(allocationJson(equipmentId, PROJECT, quantity)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return id(response);
    }

    private static String equipmentJson(long categoryId, String name, int quantity, int minimum, String condition) {
        return """
                {"categoryId":%d,"name":"%s","quantity":%d,"minimumStock":%d,"condition":"%s","location":"Depot"}
                """.formatted(categoryId, name, quantity, minimum, condition);
    }

    private static String allocationJson(long equipmentId, String projectId, int quantity) {
        return """
                {"equipmentId":%d,"recoveryProjectId":"%s","quantity":%d,"notes":"test"}
                """.formatted(equipmentId, projectId, quantity);
    }

    private long id(String body) throws Exception {
        JsonNode node = json.readTree(body);
        return node.get("id").asLong();
    }
}
