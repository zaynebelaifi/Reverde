package com.reverde.incident.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

@Schema(description = "Damage to save")
public record DamageAssessmentRequest(

        @NotNull(message = "Incident ID is required")
        @Positive
        @Schema(description = "Incident id", example = "25")
        Long incidentId,

        @NotNull(message = "Burned area is required")
        @PositiveOrZero(message = "Burned area cannot be negative")
        @Schema(description = "Burned area in hectares, 0 or more", example = "12.5")
        Double burnedAreaHa,

        @NotBlank(message = "Severity is required")
        @Size(max = 255)
        @Schema(description = "How serious the damage is, in your own words", example = "High")
        String severity,

        @Size(max = 4000)
        @Schema(description = "Optional notes", example = "Pine trees burned on the north side")
        String notes

) {
}