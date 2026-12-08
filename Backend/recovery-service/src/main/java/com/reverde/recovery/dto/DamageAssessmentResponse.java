package com.reverde.recovery.dto;

/** Read-only projection returned by incident-service; Recovery does not own or persist these rows. */
public record DamageAssessmentResponse(Long id, Long incidentId, Double burnedAreaHa,
                                       String severity, String notes) { }
