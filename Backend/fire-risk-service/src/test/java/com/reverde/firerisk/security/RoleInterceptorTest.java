package com.reverde.firerisk.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RoleInterceptorTest {
    private static final String KEYCLOAK_ID = "3f2b8a1e-6c1d-4b8e-9a52-0d7c1f6e2b41";

    private final RoleInterceptor interceptor = new RoleInterceptor();

    private MockHttpServletResponse response = new MockHttpServletResponse();

    private boolean allowed(String method, String path, String id, String role) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setRequestURI(path);
        if (id != null) {
            request.addHeader("X-User-Id", id);
        }
        if (role != null) {
            request.addHeader("X-User-Role", role);
        }
        response = new MockHttpServletResponse();
        return interceptor.preHandle(request, response, new Object());
    }

    @Test
    void everyoneLoggedInCanRead() throws Exception {
        assertTrue(allowed("GET", "/risk-assessments", KEYCLOAK_ID, "REPORTER"));
        assertTrue(allowed("GET", "/risk-assessments/latest", KEYCLOAK_ID, "REPORTER"));
        assertTrue(allowed("GET", "/weather-records", KEYCLOAK_ID, "REPORTER"));
        assertTrue(allowed("GET", "/risk-thresholds", KEYCLOAK_ID, "REPORTER"));
    }

    @Test
    void aReporterCannotWriteAndGetsAClearMessage() throws Exception {
        assertFalse(allowed("POST", "/weather-records", KEYCLOAK_ID, "REPORTER"));
        assertEquals(403, response.getStatus());
        assertTrue(response.getContentAsString().contains("Only an officer"));
        assertFalse(allowed("PUT", "/risk-assessments/3", KEYCLOAK_ID, "REPORTER"));
        assertFalse(allowed("DELETE", "/weather-records/3", KEYCLOAK_ID, "REPORTER"));
        assertFalse(allowed("POST", "/risk-assessments/calculate", KEYCLOAK_ID, "REPORTER"));
    }

    @Test
    void anOfficerEntersWeatherAndRiskDataButCannotChangeThresholds() throws Exception {
        assertTrue(allowed("POST", "/weather-records", KEYCLOAK_ID, "OFFICER"));
        assertTrue(allowed("PUT", "/risk-assessments/3", KEYCLOAK_ID, "OFFICER"));
        assertTrue(allowed("DELETE", "/weather-records/3", KEYCLOAK_ID, "OFFICER"));
        assertTrue(allowed("POST", "/risk-assessments/calculate", KEYCLOAK_ID, "OFFICER"));
        assertFalse(allowed("POST", "/risk-thresholds", KEYCLOAK_ID, "OFFICER"));
        assertEquals(403, response.getStatus());
        assertTrue(response.getContentAsString().contains("Only an administrator"));
        assertFalse(allowed("PUT", "/risk-thresholds/3", KEYCLOAK_ID, "OFFICER"));
        assertFalse(allowed("DELETE", "/risk-thresholds/3", KEYCLOAK_ID, "OFFICER"));
    }

    @Test
    void anAdminCanDoEverything() throws Exception {
        assertTrue(allowed("POST", "/risk-thresholds", KEYCLOAK_ID, "ADMIN"));
        assertTrue(allowed("DELETE", "/risk-thresholds/3", KEYCLOAK_ID, "ADMIN"));
        assertTrue(allowed("POST", "/weather-records", KEYCLOAK_ID, "ADMIN"));
    }

    @Test
    void otherServicesWithoutUserHeadersAreTrusted() throws Exception {
        assertTrue(allowed("POST", "/weather-records", null, null));
        assertTrue(allowed("GET", "/risk-assessments/latest", null, null));
    }

    @Test
    void unreadableHeadersGetTheFewestRights() throws Exception {
        assertFalse(allowed("POST", "/weather-records", "not a valid id!", "ADMIN"));
        assertFalse(allowed("POST", "/weather-records", KEYCLOAK_ID, "SERVICE"));
        assertFalse(allowed("POST", "/weather-records", KEYCLOAK_ID, null));
        assertFalse(allowed("POST", "/weather-records", KEYCLOAK_ID, "SUPERUSER"));
    }
}
