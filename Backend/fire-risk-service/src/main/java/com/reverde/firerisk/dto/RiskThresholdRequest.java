package com.reverde.firerisk.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import com.reverde.firerisk.entity.RiskLevel;
import jakarta.validation.constraints.*;

@Schema(description = "Score range to save")
public record RiskThresholdRequest(
        @Schema(description = "Risk level", example = "HIGH") @NotNull RiskLevel riskLevel,
        @Schema(description = "Lowest score of the level", example = "55") @NotNull @Min(0) @Max(100) Integer minimumScore,
        @Schema(description = "Highest score of the level", example = "74") @NotNull @Min(0) @Max(100) Integer maximumScore) {
    @Schema(hidden = true)
    @AssertTrue(message = "minimumScore must not exceed maximumScore")
    public boolean isScoreRangeValid() {
        return minimumScore == null || maximumScore == null || minimumScore <= maximumScore;
    }
}