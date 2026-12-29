package com.reverde.incident.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import java.time.LocalDate;

@Schema(description = "Fire to report")
public record FireIncidentRequest(

        @NotNull(message = "Forest zone ID is required")
        @Positive(message = "Forest zone ID must be positive")
        @Schema(description = "Forest zone id, from Forest & Biodiversity", example = "7")
        Long forestZoneId,

        @NotNull(message = "Fire date is required")
        @PastOrPresent(message = "Fire date cannot be in the future")
        @Schema(description = "Day of the fire, not in the future", example = "2026-12-28")
        LocalDate fireDate,

        @NotNull(message = "Latitude is required")
        @DecimalMin(value = "30.2", message = "The location must be in Tunisia (latitude 30.2 to 37.6)")
        @DecimalMax(value = "37.6", message = "The location must be in Tunisia (latitude 30.2 to 37.6)")
        @Schema(description = "Latitude, in Tunisia: 30.2 to 37.6", example = "36.7775")
        Double latitude,

        @NotNull(message = "Longitude is required")
        @DecimalMin(value = "7.5", message = "The location must be in Tunisia (longitude 7.5 to 11.6)")
        @DecimalMax(value = "11.6", message = "The location must be in Tunisia (longitude 7.5 to 11.6)")
        @Schema(description = "Longitude, in Tunisia: 7.5 to 11.6", example = "8.6880")
        Double longitude

) {
}