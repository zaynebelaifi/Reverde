package com.reverde.firerisk.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.time.Instant;

public record WeatherRecordRequest(
        @NotNull @Positive Long forestZoneId,
        @NotNull @DecimalMin("-100.00") @DecimalMax("100.00") BigDecimal temperatureCelsius,
        @NotNull @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal humidityPercent,
        @NotNull @DecimalMin("0.00") @DecimalMax("400.00") BigDecimal windSpeedKph,
        @NotNull @DecimalMin("0.00") @DecimalMax("1000.00") BigDecimal rainfallMm,
        @NotNull Instant recordedAt) {

    @AssertTrue(message = "recordedAt cannot be in the future")
    public boolean isRecordedAtNotInTheFuture() {
        return recordedAt == null || recordedAt.isBefore(Instant.now().plusSeconds(300));
    }
}