package com.reverde.firerisk.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record WeatherRecordResponse(Long id, String forestZone, BigDecimal temperatureCelsius,
        BigDecimal humidityPercent, BigDecimal windSpeedKph, BigDecimal rainfallMm, Instant recordedAt) {}