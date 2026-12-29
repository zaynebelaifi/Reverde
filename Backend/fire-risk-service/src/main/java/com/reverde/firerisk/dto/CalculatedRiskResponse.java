package com.reverde.firerisk.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** source is ANALYTICS (prediction from analytics-service) or RULES (local fallback). */
@Schema(description = "Result of a calculation")
public record CalculatedRiskResponse(
        RiskAssessmentResponse assessment,
        @Schema(description = "ANALYTICS or RULES", example = "ANALYTICS") String source,
        @Schema(description = "Model or rules version that gave the score") String modelVersion) {}
