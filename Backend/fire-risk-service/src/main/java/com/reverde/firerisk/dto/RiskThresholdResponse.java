package com.reverde.firerisk.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import com.reverde.firerisk.entity.RiskLevel;

@Schema(description = "Score range of a risk level")
public record RiskThresholdResponse(
        @Schema(description = "Id", example = "1") Long id,
        @Schema(description = "Risk level", example = "HIGH") RiskLevel riskLevel,
        @Schema(description = "Lowest score of the level", example = "55") Integer minimumScore,
        @Schema(description = "Highest score of the level", example = "74") Integer maximumScore) {}