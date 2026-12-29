package com.reverde.firerisk.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Schema(description = "Weather record to calculate from")
public record CalculateRiskRequest(
        @Schema(description = "Weather record id", example = "1") @NotNull @Positive Long weatherRecordId) {}
