package com.reverde.incident.controller;

import io.swagger.v3.oas.annotations.media.Schema;
import java.net.InetAddress;
import java.net.UnknownHostException;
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
    @Operation(summary = "Check incident service connectivity",
            description = "Public. Shows that the service is running and which instance answered.")
    public ServiceIdentity hello() {
        int port = environment.getProperty("local.server.port", Integer.class,
                environment.getProperty("server.port", Integer.class, 8083));
        return new ServiceIdentity("incident-service", "UP", "Incident service is ready", port, instance(), Instant.now());
    }

    private static String instance() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (UnknownHostException exception) {
            return "unknown";
        }
    }

    public record ServiceIdentity(
            @Schema(description = "Service name", example = "incident-service") String service,
            @Schema(description = "UP when it is running", example = "UP") String status,
            @Schema(description = "Short message") String message,
            @Schema(description = "Port of the instance", example = "8083") int port,
            @Schema(description = "Computer or container that answered", example = "3f2a91c0b7de") String instance,
            @Schema(description = "Time of the answer, in UTC") Instant timestamp) {}
}
