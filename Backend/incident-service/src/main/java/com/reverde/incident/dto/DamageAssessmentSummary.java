package com.reverde.incident.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import com.reverde.incident.entity.DamageAssessment;

@Schema(description = "Damage of an incident")
public record DamageAssessmentSummary(
        @Schema(description = "Assessment id", example = "1")
        Long id,
        @Schema(description = "Incident id", example = "25")
        Long incidentId,
        @Schema(description = "Burned area in hectares, 0 or more", example = "12.5")
        Double burnedAreaHa,
        @Schema(description = "How serious the damage is, in your own words", example = "High")
        String severity,
        @Schema(description = "Optional notes", example = "Pine trees burned on the north side")
        String notes) {
    public static DamageAssessmentSummary from(DamageAssessment assessment) {
        return new DamageAssessmentSummary(assessment.getId(), assessment.getIncidentId(), assessment.getBurnedAreaHa(),
                assessment.getSeverity(), assessment.getNotes());
    }
}
