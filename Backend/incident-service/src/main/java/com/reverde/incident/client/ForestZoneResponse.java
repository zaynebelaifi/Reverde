package com.reverde.incident.client;

/** Consumer DTO matching ForestDtos.ZoneResponse, without sharing JPA entities. */
public record ForestZoneResponse(Long id, String name, String governorate,
                                 Double latitude, Double longitude) {}
