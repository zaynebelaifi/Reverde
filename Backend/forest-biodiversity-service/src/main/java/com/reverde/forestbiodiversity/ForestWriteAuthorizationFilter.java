package com.reverde.forestbiodiversity;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Defense in depth for the Forest service. The gateway validates the Keycloak token and forwards these headers;
 * direct write calls without that verified identity never reach a controller.
 */
@Component
public class ForestWriteAuthorizationFilter extends OncePerRequestFilter {
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!isWrite(request) || !isForestWrite(request.getRequestURI())) {
            chain.doFilter(request, response);
            return;
        }

        String userId = request.getHeader("X-User-Id");
        String role = request.getHeader("X-User-Role");
        if (userId == null || userId.isBlank() || role == null || role.isBlank()) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "A logged-in account is required");
            return;
        }
        if (isOfficerOperation(request.getRequestURI()) && !"OFFICER".equals(role) && !"ADMIN".equals(role)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "An OFFICER or ADMIN account is required");
            return;
        }
        if (isAdminOperation(request.getRequestURI()) && !"ADMIN".equals(role)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "An ADMIN account is required");
            return;
        }
        chain.doFilter(request, response);
    }

    private boolean isWrite(HttpServletRequest request) {
        String method = request.getMethod();
        return !HttpMethod.GET.matches(method) && !HttpMethod.HEAD.matches(method) && !HttpMethod.OPTIONS.matches(method);
    }

    private boolean isForestWrite(String uri) {
        return uri.equals("/api/forest-zones") || uri.startsWith("/api/forest-zones/")
                || uri.equals("/api/species") || uri.startsWith("/api/species/")
                || uri.equals("/api/biodiversity-observations") || uri.startsWith("/api/biodiversity-observations/")
                || uri.equals("/api/v1/forest/admin/jobs") || uri.startsWith("/api/v1/forest/admin/jobs/");
    }

    private boolean isOfficerOperation(String uri) {
        return uri.equals("/api/forest-zones") || uri.startsWith("/api/forest-zones/")
                || uri.equals("/api/species") || uri.startsWith("/api/species/")
                || uri.startsWith("/api/biodiversity-observations/")
                || isAdminOperation(uri);
    }

    private boolean isAdminOperation(String uri) {
        return uri.equals("/api/v1/forest/admin/jobs") || uri.startsWith("/api/v1/forest/admin/jobs/");
    }
}
