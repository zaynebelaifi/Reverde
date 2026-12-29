package com.reverde.firerisk.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import com.reverde.firerisk.entity.RiskLevel;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.Instant;

@Schema(description = "Risk assessment to save")
public record RiskAssessmentRequest(
        @Schema(description = "Forest zone id, from Forest & Biodiversity", example = "5") @NotNull @Positive Long forestZoneId,
        @Schema(description = "Fire risk from 0 (none) to 100 (extreme)", example = "72") @NotNull @Min(0) @Max(100) Integer riskScore,
        @Schema(description = "Optional: calculated from the score", example = "HIGH") RiskLevel riskLevel,
        @Schema(description = "Date of the assessment, in UTC, not in the future", example = "2026-12-28T12:00:00Z") @NotNull Instant assessedAt,
        @Schema(description = "Weather record used, if any", example = "1") Long weatherRecordId) {

    /** riskLevel is optional: the level is always calculated from the score with the thresholds. */
    @Schema(hidden = true)
    @AssertTrue(message = "assessedAt cannot be in the future")
    public boolean isAssessedAtNotInTheFuture() {
        return assessedAt == null || assessedAt.isBefore(Instant.now().plusSeconds(300));
    }
}