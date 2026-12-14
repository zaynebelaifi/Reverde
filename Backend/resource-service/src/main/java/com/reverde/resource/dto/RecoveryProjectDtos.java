package com.reverde.resource.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

/** Recovery projects known locally, received from recovery-service through RabbitMQ. */
public final class RecoveryProjectDtos {

    private RecoveryProjectDtos() { }

    @Schema(name = "RecoveryProjectRef")
    public record RecoveryProjectRefResponse(
            @Schema(example = "3f2b7c1e-8a4d-4f6b-9c2e-1d5a7b9e0c11") UUID id,
            @Schema(example = "Tabarka replanting 2026") String name,
            @Schema(example = "6") String incidentId,
            @Schema(description = "When recovery-service created the project") Instant announcedAt,
            @Schema(description = "When this service received the RecoveryProjectCreated event") Instant receivedAt) { }
}
