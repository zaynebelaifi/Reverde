package com.reverde.firerisk.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;

public record WeatherRecordRequest(
        @NotBlank @Size(max = 120) String forestZone,
        @NotNull @DecimalMin("-100.00") @DecimalMax("100.00") BigDecimal temperatureCelsius,
        @NotNull @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal humidityPercent,
        @NotNull @DecimalMin("0.00") BigDecimal windSpeedKph,
        @NotNull @DecimalMin("0.00") BigDecimal rainfallMm,
        @NotNull Instant recordedAt) {}