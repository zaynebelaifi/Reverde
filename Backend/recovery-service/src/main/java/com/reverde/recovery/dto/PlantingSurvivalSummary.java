package com.reverde.recovery.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record PlantingSurvivalSummary(
    UUID projectId,
    int plantingRecords,
    long plantsPlanted,
    long plantsInspected,
    long alivePlants,
    long deadPlants,
    BigDecimal survivalRatePercent,
    LocalDate asOf
) { }
