package com.reverde.resource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** Search and sort of categories and allocations, and PDF export of the three lists. Every test is rolled back. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(ResourceTestIdentity.class)
@Transactional
class ResourceSearchAndExportTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    private JsonNode create(String path, Map<String, Object> body) throws Exception {
        return json.readTree(mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body))).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    private List<String> names(String field, String path) throws Exception {
        return json.readTree(mvc.perform(get(path)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).findValuesAsText(field);
    }

    private String pdf(String path, String fileName) throws Exception {
        byte[] file = mvc.perform(get(path).accept("application/pdf")).andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"" + fileName + "\""))
                .andReturn().getResponse().getContentAsByteArray();
        PdfReader reader = new PdfReader(file);
        StringBuilder text = new StringBuilder();
        for (int page = 1; page <= reader.getNumberOfPages(); page++) {
            text.append(new PdfTextExtractor(reader).getTextFromPage(page));
        }
        return text.toString();
    }

    @BeforeEach
    void records() throws Exception {
        long full = create("/api/resource-categories", Map.of("name", "Xtools", "description", "xtest hand tools")).get("id").asLong();
        create("/api/resource-categories", Map.of("name", "xboats", "description", "xtest rescue"));
        long rake = equipment(full, "Xrake", 40);
        long saw = equipment(full, "Xsaw", 9);
        create("/api/resource-allocations", Map.of("equipmentId", rake, "quantity", 3, "notes", "xtest north side"));
        create("/api/resource-allocations", Map.of("equipmentId", saw, "quantity", 5));
    }

    private long equipment(long category, String name, int quantity) throws Exception {
        return create("/api/equipment", Map.of("categoryId", category, "name", name, "quantity", quantity,
                "minimumStock", 5, "condition", "GOOD", "location", "Xdepot")).get("id").asLong();
    }

    @Test
    void categoriesAreSearchedAndSorted() throws Exception {
        assertThat(names("name", "/api/resource-categories?search=XTEST")).containsExactly("xboats", "Xtools");
        assertThat(names("name", "/api/resource-categories?search=xtest&sort=equipmentCount,desc")).containsExactly("Xtools", "xboats");
        assertThat(names("name", "/api/resource-categories?search=rescue")).contains("xboats").doesNotContain("Xtools");
    }

    @Test
    void allocationsAreSearchedByEquipmentAndNotes() throws Exception {
        assertThat(names("equipmentName", "/api/resource-allocations?search=xsaw")).containsExactly("Xsaw");
        assertThat(names("equipmentName", "/api/resource-allocations?search=NORTH side")).containsExactly("Xrake");
        assertThat(names("equipmentName", "/api/resource-allocations?search=xsaw&sort=quantity,desc")).containsExactly("Xsaw");
        assertThat(names("equipmentName", "/api/resource-allocations?search=xsaw&status=RETURNED")).isEmpty();
    }

    @Test
    void wrongSortIs400() throws Exception {
        for (String path : new String[] {"/api/resource-categories?sort=color", "/api/resource-categories?sort=name,up",
                "/api/resource-categories/export?sort=color", "/api/equipment/export?sort=color,asc",
                "/api/resource-allocations/export?sort=color,asc", "/api/equipment/export?condition=SHINY"}) {
            mvc.perform(get(path)).andExpect(status().isBadRequest())
                    .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.status").value(400));
        }
    }

    @Test
    void pdfHoldsTheSameRecordsAsTheSearch() throws Exception {
        String equipment = pdf("/api/equipment/export?location=xdepot&sort=quantity,asc", "equipment.pdf");
        assertThat(equipment).contains("Equipment inventory", "2 records", "Location: xdepot", "Xrake", "37", "LOW");
        assertThat(equipment.indexOf("Xsaw")).isLessThan(equipment.indexOf("Xrake"));
        assertThat(pdf("/api/equipment/export?name=xrake&lowStock=false", "equipment.pdf"))
                .contains("1 record", "Low stock: no").doesNotContain("Xsaw");
        assertThat(pdf("/api/resource-allocations/export?search=xrake&status=ACTIVE", "allocations.pdf"))
                .contains("Resource allocations", "1 record", "Status: Active", "xtest north side").doesNotContain("Xsaw");
        assertThat(pdf("/api/resource-categories/export?search=xtest", "categories.pdf")).contains("Xtools", "xboats");
        assertThat(pdf("/api/equipment/export?name=nothing-has-this-name", "equipment.pdf"))
                .contains("0 records", "No record matches this search.");
    }

    /** The file has every matching record, not only the first page of the list. */
    @Test
    void pdfIsNotLimitedToOnePage() throws Exception {
        long category = create("/api/resource-categories", Map.of("name", "Xbulk")).get("id").asLong();
        for (int i = 0; i < 45; i++) {
            equipment(category, "Xbulk item " + i, 20);
        }
        assertThat(pdf("/api/equipment/export?categoryId=" + category, "equipment.pdf"))
                .contains("45 records", "Category: Xbulk", "Xbulk item 44", "Page 2");
    }
}
