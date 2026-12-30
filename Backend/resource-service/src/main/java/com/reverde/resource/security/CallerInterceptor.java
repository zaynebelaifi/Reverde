package com.reverde.resource.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Role rule of the whole /api/** of this service: any signed-in user reads, only OFFICER and ADMIN change data.
 * The Gateway checks the Keycloak token and passes the user in X-User-* headers; it removes the headers a client sends.
 * Runs before the controller, so a refused call never reaches validation or the business code.
 */
@Component
public class CallerInterceptor implements HandlerInterceptor {

    static final String USER_ID = "X-User-Id";
    static final String USER_ROLE = "X-User-Role";
    private static final Set<String> READ_METHODS = Set.of("GET", "HEAD", "OPTIONS");
    private static final Set<String> MANAGER_ROLES = Set.of("OFFICER", "ADMIN");

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String userId = request.getHeader(USER_ID);
        if (userId == null || userId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in to continue.");
        }
        String role = request.getHeader(USER_ROLE);
        if (!READ_METHODS.contains(request.getMethod()) && (role == null || !MANAGER_ROLES.contains(role))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "This action needs an officer or administrator account.");
        }
        return true;
    }
}
