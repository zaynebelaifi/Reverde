package com.reverde.incident.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import com.reverde.incident.entity.IncidentStatus;
import java.time.LocalDate;

@Schema(description = "Incident with the name of its forest zone")
public record IncidentContext(
        @Schema(description = "Incident id", example = "25")
        Long id,
        @Schema(description = "REPORTED, then VERIFIED, then CLOSED", example = "REPORTED")
        IncidentStatus status,
        @Schema(description = "Forest zone id, from Forest & Biodiversity", example = "7")
        Long forestZoneId,
        @Schema(description = "Current name of the zone", example = "Ain Draham forest")
        String forestZoneName,
        @Schema(description = "Day of the fire, not in the future", example = "2026-12-28")
        LocalDate fireDate,
        @Schema(description = "Latitude, in Tunisia: 30.2 to 37.6", example = "36.7775")
        Double latitude,
        @Schema(description = "Longitude, in Tunisia: 7.5 to 11.6", example = "8.6880")
        Double longitude) {}
