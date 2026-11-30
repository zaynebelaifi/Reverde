package com.reverde.firerisk.dto;

import com.reverde.firerisk.entity.RiskLevel;
import jakarta.validation.constraints.*;

public record RiskThresholdRequest(@NotNull RiskLevel riskLevel,
        @NotNull @Min(0) @Max(100) Integer minimumScore,
        @NotNull @Min(0) @Max(100) Integer maximumScore) {
    @AssertTrue(message = "minimumScore must not exceed maximumScore")
    public boolean isScoreRangeValid() {
        return minimumScore == null || maximumScore == null || minimumScore <= maximumScore;
    }
}