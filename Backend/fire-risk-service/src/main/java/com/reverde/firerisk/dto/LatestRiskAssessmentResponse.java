package com.reverde.firerisk.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import com.reverde.firerisk.entity.RiskLevel;
import java.time.Instant;

@Schema(description = "Latest fire risk of a zone")
public record LatestRiskAssessmentResponse(
        @Schema(description = "Id", example = "1") Long id,
        @Schema(description = "Forest zone id, from Forest & Biodiversity", example = "5") Long forestZoneId,
        @Schema(description = "Risk level", example = "HIGH") RiskLevel riskLevel,
        @Schema(description = "Fire risk from 0 (none) to 100 (extreme)", example = "72") Integer riskScore,
        @Schema(description = "Date of the assessment, in UTC, not in the future", example = "2026-12-28T12:00:00Z") Instant assessedAt) {}