package com.reverde.incident.dto;

import jakarta.validation.constraints.*;
import java.time.LocalDate;

public record FireIncidentRequest(

        @NotNull(message = "Forest zone ID is required")
        @Positive(message = "Forest zone ID must be positive")
        Long forestZoneId,

        @NotNull(message = "Fire date is required")
        @PastOrPresent(message = "Fire date cannot be in the future")
        LocalDate fireDate,

        @NotNull(message = "Latitude is required")
        @Min(value = -90, message = "Invalid latitude")
        @Max(value = 90, message = "Invalid latitude")
        Double latitude,

        @NotNull(message = "Longitude is required")
        @Min(value = -180, message = "Invalid longitude")
        @Max(value = 180, message = "Invalid longitude")
        Double longitude

) {
}