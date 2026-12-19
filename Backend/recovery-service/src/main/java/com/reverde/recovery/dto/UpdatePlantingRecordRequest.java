package com.reverde.recovery.dto;

import java.time.LocalDate;

public record UpdatePlantingRecordRequest(
    String speciesId,
    int quantity,
    LocalDate plantedOn,
    Double latitude,
    Double longitude,
    String notes
) { }
