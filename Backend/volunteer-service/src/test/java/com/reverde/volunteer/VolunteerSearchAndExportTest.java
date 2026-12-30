package com.reverde.volunteer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import com.reverde.volunteer.client.KeycloakAdminClient;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/** Search, sort and PDF export of the three lists. Every test is rolled back. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class VolunteerSearchAndExportTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @MockBean KeycloakAdminClient keycloak;

    private static MockHttpServletRequestBuilder as(String user, String role, MockHttpServletRequestBuilder request) {
        return request.header("X-User-Id", user).header("X-User-Name", user).header("X-User-Email", user + "@example.tn")
            .header("X-User-Role", role).contentType(MediaType.APPLICATION_JSON);
    }
    private static MockHttpServletRequestBuilder officer(MockHttpServletRequestBuilder request) { return as("officer", "OFFICER", request); }
    private JsonNode body(MockHttpServletRequestBuilder request) throws Exception {
        return json.readTree(mvc.perform(request).andExpect(status().is2xxSuccessful()).andReturn().getResponse().getContentAsString());
    }
    private List<String> names(String field, MockHttpServletRequestBuilder request) throws Exception { return body(request).findValuesAsText(field); }
    private String pdf(MockHttpServletRequestBuilder request, String fileName) throws Exception {
        byte[] file = mvc.perform(request.accept("application/pdf")).andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_PDF))
            .andExpect(header().string("Content-Disposition", "attachment; filename=\"" + fileName + "\""))
            .andReturn().getResponse().getContentAsByteArray();
        PdfReader reader = new PdfReader(file);
        StringBuilder text = new StringBuilder();
        for (int page = 1; page <= reader.getNumberOfPages(); page++) text.append(new PdfTextExtractor(reader).getTextFromPage(page));
        return text.toString();
    }

    @BeforeEach void records() throws Exception {
        long zied = volunteer("Zied Xtest", "zied@xtest.tn", "LIMITED");
        long amal = volunteer("amal Xtest", "100%_amal@xtest.tn", "AVAILABLE");
        long planting = activity("Xplanting", "2027-03-01", "Tabarka xtest");
        long cleanup = activity("Xcleanup", "2027-02-01", "Aïn Draham xtest");
        register(zied, planting);
        long attended = register(amal, cleanup);
        body(officer(put("/api/registrations/" + attended)).content("{\"attended\":true}"));
    }
    private long volunteer(String name, String email, String availability) throws Exception {
        return body(officer(post("/api/volunteers")).content(json.writeValueAsString(java.util.Map.of("name", name, "email", email,
            "availability", availability)))).get("id").asLong();
    }
    private long activity(String name, String date, String location) throws Exception {
        return body(officer(post("/api/activities")).content(json.writeValueAsString(java.util.Map.of("name", name, "date", date,
            "location", location)))).get("id").asLong();
    }
    private long register(long volunteer, long activity) throws Exception {
        return body(officer(post("/api/registrations")).content("{\"volunteerId\":" + volunteer + ",\"activityId\":" + activity + "}")).get("id").asLong();
    }

    @Test void volunteersAreSearchedFilteredAndSorted() throws Exception {
        assertThat(names("name", officer(get("/api/volunteers?search=XTEST&sort=name,asc")))).containsExactly("amal Xtest", "Zied Xtest");
        assertThat(names("name", officer(get("/api/volunteers?search=xtest&sort=name,desc")))).containsExactly("Zied Xtest", "amal Xtest");
        assertThat(names("name", officer(get("/api/volunteers?search=xtest&availability=LIMITED")))).containsExactly("Zied Xtest");
        // % and _ are ordinary characters, not wildcards.
        assertThat(names("name", officer(get("/api/volunteers").param("search", "%_a")))).containsExactly("amal Xtest");
        assertThat(names("name", officer(get("/api/volunteers").param("search", "z%d")))).isEmpty();
    }

    @Test void activitiesAreSearchedAndSortedByDateByDefault() throws Exception {
        assertThat(names("name", officer(get("/api/activities?search=xtest")))).containsExactly("Xcleanup", "Xplanting");
        assertThat(names("name", officer(get("/api/activities?search=xtest&sort=date,desc")))).containsExactly("Xplanting", "Xcleanup");
        assertThat(names("name", as("kc-1", "REPORTER", get("/api/activities?search=tabarka xtest")))).containsExactly("Xplanting");
    }

    @Test void registrationsAreSearchedFilteredAndSorted() throws Exception {
        assertThat(names("volunteerName", officer(get("/api/registrations?search=xtest&sort=volunteerName"))))
            .containsExactly("amal Xtest", "Zied Xtest");
        assertThat(names("activityName", officer(get("/api/registrations?search=xtest&sort=activityDate,desc"))))
            .containsExactly("Xplanting", "Xcleanup");
        assertThat(names("volunteerName", officer(get("/api/registrations?search=xtest&attended=true")))).containsExactly("amal Xtest");
        assertThat(names("volunteerName", officer(get("/api/registrations?search=xplanting")))).containsExactly("Zied Xtest");
    }

    @Test void wrongSortOrFilterIs400() throws Exception {
        for (String path : new String[] {"/api/volunteers?sort=keycloakSubject,asc", "/api/volunteers?sort=name,up", "/api/volunteers?availability=MAYBE",
            "/api/activities?sort=x", "/api/registrations?sort=volunteer.email", "/api/registrations?attended=perhaps",
            "/api/volunteers/export?sort=x", "/api/activities/export?sort=x", "/api/registrations/export?sort=x"}) {
            mvc.perform(officer(get(path))).andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON)).andExpect(jsonPath("$.status").value(400));
        }
    }

    @Test void pdfHoldsTheSameRecordsAsTheSearch() throws Exception {
        assertThat(pdf(officer(get("/api/volunteers/export?search=zied")), "volunteers.pdf"))
            .contains("Volunteers", "1 record", "Search: zied", "Zied Xtest", "zied@xtest.tn", "Limited").doesNotContain("amal");
        assertThat(pdf(as("kc-1", "REPORTER", get("/api/activities/export?search=xtest")), "activities.pdf"))
            .contains("Xplanting", "Xcleanup", "Aïn Draham xtest", "1 / 20");
        assertThat(pdf(officer(get("/api/registrations/export?attended=true&search=xtest")), "registrations.pdf"))
            .contains("amal Xtest", "Attended: yes").doesNotContain("Zied");
        assertThat(pdf(officer(get("/api/volunteers/export?search=nobody-has-this-name")), "volunteers.pdf"))
            .contains("0 records", "No record matches this search.");
    }

    @Test void longAndArabicListsBecomeSeveralPages() throws Exception {
        for (int i = 0; i < 60; i++) volunteer("أميرة بن سالم " + i, "arabic" + i + "@xtest.tn", "AVAILABLE");
        byte[] file = mvc.perform(officer(get("/api/volunteers/export?search=سالم"))).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        assertThat(new PdfReader(file).getNumberOfPages()).isGreaterThan(1);
    }

    @Test void exportsKeepTheAccessRulesOfTheLists() throws Exception {
        mvc.perform(get("/api/volunteers/export")).andExpect(status().isUnauthorized());
        for (String path : new String[] {"/api/volunteers/export", "/api/registrations/export"}) {
            mvc.perform(as("kc-1", "VOLUNTEER", get(path)).accept("application/pdf")).andExpect(status().isForbidden())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        }
        body(as("kc-own", "REPORTER", post("/api/volunteers/me")).content("{\"availability\":\"AVAILABLE\"}"));
        assertThat(pdf(as("kc-own", "VOLUNTEER", get("/api/registrations/me/export")), "my-enrollments.pdf"))
            .contains("My enrollments", "0 records").doesNotContain("Zied");
    }
}
