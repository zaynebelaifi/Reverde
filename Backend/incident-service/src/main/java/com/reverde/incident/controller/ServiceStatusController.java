package com.reverde.incident.controller;

import java.time.Instant;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.core.env.Environment;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Service connectivity")
public class ServiceStatusController {
    private final Environment environment;

    public ServiceStatusController(Environment environment) { this.environment = environment; }

    @GetMapping("/hello")
    @Operation(summary = "Check incident service connectivity")
    public ServiceIdentity hello() {
        int port = environment.getProperty("local.server.port", Integer.class,
                environment.getProperty("server.port", Integer.class, 8083));
        return new ServiceIdentity("incident-service", "UP", "Incident service is ready", port, Instant.now());
    }

    public record ServiceIdentity(String service, String status, String message, int port, Instant timestamp) {}
}
