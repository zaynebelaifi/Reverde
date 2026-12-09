package com.reverde.incident.dto;

import com.reverde.incident.entity.FireIncident;
import com.reverde.incident.entity.IncidentStatus;

/** Small read contract used by Recovery and Biodiversity. */
public record IncidentSummary(Long id, IncidentStatus status, Long forestZoneId) {
    public static IncidentSummary from(FireIncident incident) {
        return new IncidentSummary(incident.getId(), incident.getStatus(), incident.getForestZoneId());
    }
}
