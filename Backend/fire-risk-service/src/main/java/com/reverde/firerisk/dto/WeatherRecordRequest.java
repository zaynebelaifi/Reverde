package com.reverde.firerisk.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.time.Instant;

@Schema(description = "Weather observation to save")
public record WeatherRecordRequest(
        @Schema(description = "Forest zone id, from Forest & Biodiversity", example = "5") @NotNull @Positive Long forestZoneId,
        @Schema(description = "Temperature in °C", example = "38.5") @NotNull @DecimalMin("-100.00") @DecimalMax("100.00") BigDecimal temperatureCelsius,
        @Schema(description = "Air humidity in %", example = "18") @NotNull @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal humidityPercent,
        @Schema(description = "Wind speed in km/h", example = "35") @NotNull @DecimalMin("0.00") @DecimalMax("400.00") BigDecimal windSpeedKph,
        @Schema(description = "Rainfall in mm", example = "0") @NotNull @DecimalMin("0.00") @DecimalMax("1000.00") BigDecimal rainfallMm,
        @Schema(description = "When the weather was observed, in UTC, not in the future", example = "2026-12-28T12:00:00Z") @NotNull Instant recordedAt) {

    @Schema(hidden = true)
    @AssertTrue(message = "recordedAt cannot be in the future")
    public boolean isRecordedAtNotInTheFuture() {
        return recordedAt == null || recordedAt.isBefore(Instant.now().plusSeconds(300));
    }
}