package com.reverde.incident.event;

import com.reverde.incident.entity.FireIncident;
import com.reverde.incident.security.Caller;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record IncidentVerified(String eventId, String type, Instant occurredAt,
                               Long incidentId, Long forestZoneId, LocalDate fireDate,
                               Double latitude, Double longitude,
                               String verifiedById, String verifiedByName) {
    public static final String TYPE = "IncidentVerified";

    public static IncidentVerified of(FireIncident incident, Caller by) {
        return new IncidentVerified(UUID.randomUUID().toString(), TYPE, Instant.now(),
                incident.getId(), incident.getForestZoneId(), incident.getFireDate(),
                incident.getLatitude(), incident.getLongitude(), by.userId(), by.name());
    }
}
