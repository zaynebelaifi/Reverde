package com.reverde.recovery.client;

public record DamageAssessmentResponse(Long id, Long incidentId, Double burnedAreaHa, String severity, String notes) {}
