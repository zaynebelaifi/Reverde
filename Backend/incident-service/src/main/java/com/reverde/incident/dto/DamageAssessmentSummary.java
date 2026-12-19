package com.reverde.incident.dto;

import com.reverde.incident.entity.DamageAssessment;

/**
 * Read contract for Recovery: the damage of an incident. Separate from the DamageAssessment table on purpose,
 * so a new column in incident-service never changes what other services receive.
 */
public record DamageAssessmentSummary(Long id, Long incidentId, Double burnedAreaHa, String severity, String notes) {
    public static DamageAssessmentSummary from(DamageAssessment assessment) {
        return new DamageAssessmentSummary(assessment.getId(), assessment.getIncidentId(), assessment.getBurnedAreaHa(),
                assessment.getSeverity(), assessment.getNotes());
    }
}
