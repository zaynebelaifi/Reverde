package com.reverde.recovery.event;

import java.time.Instant;
import java.time.LocalDate;

/** Payload published by Incident after an officer verifies a fire report. */
public record IncidentVerifiedEvent(String eventId, String type, Instant occurredAt,
                                    Long incidentId, Long forestZoneId, LocalDate fireDate,
                                    Double latitude, Double longitude,
                                    String verifiedById, String verifiedByName) { }
