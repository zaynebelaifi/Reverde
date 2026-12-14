package com.reverde.recovery.client;

import java.time.LocalDate;

public record IncidentContext(Long id, String status, Long forestZoneId, String forestZoneName,
                              LocalDate fireDate, Double latitude, Double longitude) {}
