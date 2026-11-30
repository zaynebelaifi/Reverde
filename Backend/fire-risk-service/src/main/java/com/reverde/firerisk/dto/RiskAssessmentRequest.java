package com.reverde.firerisk.dto;

import com.reverde.firerisk.entity.RiskLevel;
import jakarta.validation.constraints.*;
import java.time.Instant;

public record RiskAssessmentRequest(
        @NotBlank @Size(max = 120) String forestZone,
        @NotNull @Min(0) @Max(100) Integer riskScore,
        @NotNull RiskLevel riskLevel,
        @NotNull Instant assessedAt,
        Long weatherRecordId) {}