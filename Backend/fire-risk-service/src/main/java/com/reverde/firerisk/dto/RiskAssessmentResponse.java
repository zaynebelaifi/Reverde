package com.reverde.firerisk.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import com.reverde.firerisk.entity.RiskAssessmentSource;
import com.reverde.firerisk.entity.RiskLevel;
import java.time.Instant;

@Schema(description = "A risk assessment")
public record RiskAssessmentResponse(
        @Schema(description = "Id", example = "1") Long id,
        @Schema(description = "Forest zone id, from Forest & Biodiversity", example = "5") Long forestZoneId,
        @Schema(description = "Fire risk from 0 (none) to 100 (extreme)", example = "72") Integer riskScore,
        @Schema(description = "Risk level", example = "HIGH") RiskLevel riskLevel,
        @Schema(description = "Date of the assessment, in UTC, not in the future", example = "2026-12-28T12:00:00Z") Instant assessedAt,
        @Schema(description = "Weather record used, if any", example = "1") Long weatherRecordId,
        @Schema(description = "MANUAL: typed by a person, ANALYTICS: predicted, RULES: local rules", example = "ANALYTICS") RiskAssessmentSource source) {}