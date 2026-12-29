package com.reverde.incident.client;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Forest zone, from Forest & Biodiversity")
public record ForestZoneResponse(
        @Schema(description = "Forest zone id", example = "7")
        Long id,
        @Schema(description = "Zone name", example = "Ain Draham forest")
        String name,
        @Schema(description = "Governorate", example = "Jendouba")
        String governorate,
        @Schema(description = "Latitude of the zone", example = "36.7775")
        Double latitude,
        @Schema(description = "Longitude of the zone", example = "8.6880")
        Double longitude) {}
