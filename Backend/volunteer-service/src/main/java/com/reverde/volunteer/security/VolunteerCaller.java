package com.reverde.volunteer.security;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Identity headers are set only by the Gateway after it verifies the Keycloak access token. */
@Component
public class VolunteerCaller {
    private final HttpServletRequest request;

    public VolunteerCaller(HttpServletRequest request) { this.request = request; }

    public String subject() {
        String id = request.getHeader("X-User-Id");
        if (id == null || id.isBlank()) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in to continue.");
        return id;
    }
    public String name() { return decoded("X-User-Name"); }
    public String email() { return decoded("X-User-Email"); }
    public String role() { subject(); return value("X-User-Role"); }
    public boolean isOfficer() { return "OFFICER".equals(role()) || "ADMIN".equals(role()); }
    public void requireSignedIn() { subject(); }
    public void requireOfficer() {
        if (!isOfficer()) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This action needs an officer or administrator account.");
    }
    public void requireCanJoin() {
        String role = role();
        if (!"REPORTER".equals(role) && !"VOLUNTEER".equals(role)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only a reporter can join the volunteer team.");
        }
    }
    public void requireVolunteer() {
        String role = role();
        if (!"VOLUNTEER".equals(role) && !"OFFICER".equals(role) && !"ADMIN".equals(role)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This page needs a volunteer account.");
        }
    }
    private String value(String key) { return request.getHeader(key) == null ? "" : request.getHeader(key); }
    private String decoded(String key) {
        try { return URLDecoder.decode(value(key), StandardCharsets.UTF_8); }
        catch (IllegalArgumentException ex) { return ""; }
    }
}
