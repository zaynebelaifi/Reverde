package com.reverde.recovery.event;

import java.time.Instant;
import java.time.LocalDateTime;

/** Consumer-owned representation of the Biodiversity approval event. */
public record BiodiversityObservationApprovedEvent(String eventId, String type, Instant occurredAt,
    Long observationId, Long forestZoneId, Long speciesId, LocalDateTime observedAt,
    String submittedBy, String reviewedById) { }
