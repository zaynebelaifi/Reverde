package com.reverde.firerisk.dto;

import com.reverde.firerisk.entity.RiskLevel;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.Instant;

public record RiskAssessmentRequest(
        @NotNull @Positive Long forestZoneId,
        @NotNull @Min(0) @Max(100) Integer riskScore,
        RiskLevel riskLevel,
        @NotNull Instant assessedAt,
        Long weatherRecordId) {

    /** riskLevel is optional: the level is always calculated from the score with the thresholds. */
    @AssertTrue(message = "assessedAt cannot be in the future")
    public boolean isAssessedAtNotInTheFuture() {
        return assessedAt == null || assessedAt.isBefore(Instant.now().plusSeconds(300));
    }
}