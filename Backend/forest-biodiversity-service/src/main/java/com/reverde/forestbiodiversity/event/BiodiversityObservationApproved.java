package com.reverde.forestbiodiversity.event;

import com.reverde.forestbiodiversity.domain.BiodiversityObservation;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

public record BiodiversityObservationApproved(
    String eventId,
    String type,
    Instant occurredAt,
    Long observationId,
    Long forestZoneId,
    Long speciesId,
    LocalDateTime observedAt,
    String submittedBy,
    String reviewedById
) {
    public static final String TYPE = "BiodiversityObservationApproved";

    public static BiodiversityObservationApproved of(BiodiversityObservation observation,
                                                     String reviewedById) {
        return new BiodiversityObservationApproved(
            UUID.randomUUID().toString(),
            TYPE,
            Instant.now(),
            observation.getId(),
            observation.getForestZone().getId(),
            observation.getSpecies().getId(),
            observation.getObservedAt(),
            observation.getSubmittedBy(),
            reviewedById
        );
    }
}
