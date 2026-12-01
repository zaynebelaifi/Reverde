package com.reverde.incident.dto;

import jakarta.validation.constraints.*;

public record DamageAssessmentRequest(

        @NotNull(message = "Incident ID is required")
        @Positive
        Long incidentId,

        @NotNull(message = "Burned area is required")
        @PositiveOrZero(message = "Burned area cannot be negative")
        Double burnedAreaHa,

        @NotBlank(message = "Severity is required")
        @Size(max = 255)
        String severity,

        @Size(max = 4000)
        String notes

) {
}