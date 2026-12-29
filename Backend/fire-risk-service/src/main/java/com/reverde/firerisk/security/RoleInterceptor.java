package com.reverde.firerisk.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Who may change what in Fire Risk (the team's role table):
 * - REPORTER, OFFICER, ADMIN (anyone logged in): view weather records, risk assessments and thresholds.
 * - OFFICER and ADMIN: enter, edit, delete and calculate weather records and risk assessments.
 * - ADMIN only: change the risk thresholds (the score ranges behind each risk level).
 * - Other microservices (no user headers): trusted, as in incident-service. Incident reads /risk-assessments/latest.
 *
 * The API gateway checks the Keycloak token and sends X-User-Id (a Keycloak id), X-User-Name and X-User-Role. It first
 * removes those headers from every client request and answers 401 on /fire-risk/** without a valid token, so a request
 * without them can only come from another service.
 */
public class RoleInterceptor implements HandlerInterceptor {

    public enum Role { REPORTER, OFFICER, ADMIN, SERVICE }

    static final String USER_ID = "X-User-Id";
    static final String USER_ROLE = "X-User-Role";
    /** Keycloak user ids are UUIDs: letters, digits and dashes only. */
    private static final Pattern USER_ID_FORMAT = Pattern.compile("[A-Za-z0-9-]{1,64}");
    private static final Set<String> READ_ONLY = Set.of("GET", "HEAD", "OPTIONS");

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if (READ_ONLY.contains(request.getMethod())) {
            return true;
        }
        Role role = roleOf(request);
        if (role == Role.SERVICE) {
            return true;
        }
        if (isThresholdPath(request.getRequestURI())) {
            if (role == Role.ADMIN) {
                return true;
            }
            return forbid(response, "Only an administrator can change risk thresholds.");
        }
        if (role == Role.OFFICER || role == Role.ADMIN) {
            return true;
        }
        return forbid(response, "Only an officer can enter or change weather and risk data.");
    }

    /** SERVICE when there are no user headers; an unreadable or unknown role gets the fewest rights (REPORTER). */
    static Role roleOf(HttpServletRequest request) {
        String id = request.getHeader(USER_ID);
        if (id == null || id.isBlank()) {
            return Role.SERVICE;
        }
        if (!USER_ID_FORMAT.matcher(id.trim()).matches()) {
            return Role.REPORTER;
        }
        try {
            Role role = Role.valueOf(String.valueOf(request.getHeader(USER_ROLE)).trim());
            return role == Role.SERVICE ? Role.REPORTER : role;
        } catch (IllegalArgumentException exception) {
            return Role.REPORTER;
        }
    }

    private static boolean isThresholdPath(String path) {
        return path != null && (path.equals("/risk-thresholds") || path.startsWith("/risk-thresholds/"));
    }

    private static boolean forbid(HttpServletResponse response, String detail) throws Exception {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType("application/problem+json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"status\":403,\"title\":\"Forbidden\",\"detail\":\"" + detail + "\"}");
        return false;
    }
}
