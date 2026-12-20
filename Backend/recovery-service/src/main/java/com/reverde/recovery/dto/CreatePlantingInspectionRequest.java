package com.reverde.recovery.dto;

import java.time.LocalDate;

public record CreatePlantingInspectionRequest(
    LocalDate inspectedOn,
    int inspectedQuantity,
    int aliveQuantity,
    int deadQuantity,
    String notes
) { }
