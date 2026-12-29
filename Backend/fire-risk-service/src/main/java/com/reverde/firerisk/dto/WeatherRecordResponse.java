package com.reverde.firerisk.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;

@Schema(description = "A weather observation")
public record WeatherRecordResponse(
        @Schema(description = "Id", example = "1") Long id,
        @Schema(description = "Forest zone id, from Forest & Biodiversity", example = "5") Long forestZoneId,
        @Schema(description = "Temperature in °C", example = "38.5") BigDecimal temperatureCelsius,
        @Schema(description = "Air humidity in %", example = "18") BigDecimal humidityPercent,
        @Schema(description = "Wind speed in km/h", example = "35") BigDecimal windSpeedKph,
        @Schema(description = "Rainfall in mm", example = "0") BigDecimal rainfallMm,
        @Schema(description = "When the weather was observed, in UTC, not in the future", example = "2026-12-28T12:00:00Z") Instant recordedAt) {}