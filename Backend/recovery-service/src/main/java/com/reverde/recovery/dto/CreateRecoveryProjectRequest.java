package com.reverde.recovery.dto;

import java.time.LocalDate;

public record CreateRecoveryProjectRequest(
    String incidentId,
    String forestZoneId,
    String name,
    String description,
    LocalDate plannedStartDate,
    LocalDate targetCompletionDate
) {}
