package com.reverde.incident.dto;

import com.reverde.incident.entity.IncidentStatus;
import java.time.LocalDate;

/** Live forest name and the fire's coordinates, not the forest zone's reference coordinates. */
public record IncidentContext(Long id, IncidentStatus status, Long forestZoneId, String forestZoneName,
                              LocalDate fireDate, Double latitude, Double longitude) {}
