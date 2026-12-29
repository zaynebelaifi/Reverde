package com.reverde.incident.security;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

public record Caller(String userId, String name, Role role) {

    public enum Role { REPORTER, OFFICER, ADMIN, SERVICE }

    public static final String USER_ID = "X-User-Id";
    public static final String USER_NAME = "X-User-Name";
    public static final String USER_ROLE = "X-User-Role";
    public static final Caller SERVICE = new Caller(null, "service", Role.SERVICE);
    private static final java.util.regex.Pattern USER_ID_FORMAT = java.util.regex.Pattern.compile("[A-Za-z0-9-]{1,64}");
    private static final String MALFORMED = "!malformed";

    public static Caller current() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            return from(attributes.getRequest());
        }
        return SERVICE;
    }

    static Caller from(HttpServletRequest request) {
        String id = request.getHeader(USER_ID);
        if (id == null || id.isBlank()) return SERVICE;
        String userId = id.trim();
        if (!USER_ID_FORMAT.matcher(userId).matches()) {
            return new Caller(MALFORMED, "", Role.REPORTER);
        }
        String name = request.getHeader(USER_NAME);
        name = name == null ? "" : URLDecoder.decode(name, StandardCharsets.UTF_8);
        if (name.length() > 100) name = name.substring(0, 100);
        Role role;
        try {
            role = Role.valueOf(String.valueOf(request.getHeader(USER_ROLE)).trim());
        } catch (IllegalArgumentException e) {
            role = Role.REPORTER;
        }
        if (role == Role.SERVICE) role = Role.REPORTER;
        return new Caller(userId, name, role);
    }

    public boolean canReview() {
        return role != Role.REPORTER;
    }

    public boolean isReporter() {
        return role == Role.REPORTER;
    }
}
