package com.reverde.recovery.dto;

import java.time.LocalDate;

/** Project details editable by Recovery. Incident and forest-zone references stay immutable. */
public record UpdateRecoveryProjectRequest(
    String name,
    String description,
    LocalDate plannedStartDate,
    LocalDate targetCompletionDate
) { }
