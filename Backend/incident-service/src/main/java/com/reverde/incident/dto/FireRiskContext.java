package com.reverde.incident.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

@Schema(description = "Fire risk of a forest zone")
public record FireRiskContext(
        @Schema(description = "Forest zone id, from Forest & Biodiversity", example = "7")
        Long forestZoneId,
        @Schema(description = "AVAILABLE, STALE (more than 3 days before the fire), NO_ASSESSMENT or UNAVAILABLE", example = "AVAILABLE")
        Status status,
        @Schema(description = "LOW, MODERATE, HIGH or VERY_HIGH", example = "HIGH")
        String riskLevel,
        @Schema(description = "Risk from 0 to 100", example = "72")
        Integer riskScore,
        @Schema(description = "When Fire Risk assessed the zone", example = "2026-12-28T12:00:00Z")
        Instant assessedAt,
        @Schema(description = "Assessment id in Fire Risk", example = "2")
        Long assessmentId,
        @Schema(description = "Explanation for the officer")
        String message) {

    public enum Status { AVAILABLE, STALE, NO_ASSESSMENT, UNAVAILABLE }

    public boolean hasRisk() {
        return status == Status.AVAILABLE || status == Status.STALE;
    }
}
