package com.reverde.incident.entity;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "damage_assessments")
@Schema(description = "A damage assessment")
public class DamageAssessment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Schema(description = "Assessment id", example = "1")
    private Long id;

    @Column(name = "incident_id", nullable = false)
    @Schema(description = "Incident id", example = "25")
    private Long incidentId;

    @Column(name = "burned_area_ha", nullable = false)
    @Schema(description = "Burned area in hectares, 0 or more", example = "12.5")
    private Double burnedAreaHa;

    @Column(nullable = false)
    @Schema(description = "How serious the damage is, in your own words", example = "High")
    private String severity;

    @Column(length = 4000)
    @Schema(description = "Optional notes", example = "Pine trees burned on the north side")
    private String notes;

    public DamageAssessment() {
    }

    public DamageAssessment(Long incidentId, Double burnedAreaHa, String severity, String notes) {
        this.incidentId = incidentId;
        this.burnedAreaHa = burnedAreaHa;
        this.severity = severity;
        this.notes = notes;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getIncidentId() {
        return incidentId;
    }

    public void setIncidentId(Long incidentId) {
        this.incidentId = incidentId;
    }

    public Double getBurnedAreaHa() {
        return burnedAreaHa;
    }

    public void setBurnedAreaHa(Double burnedAreaHa) {
        this.burnedAreaHa = burnedAreaHa;
    }

    public String getSeverity() {
        return severity;
    }

    public void setSeverity(String severity) {
        this.severity = severity;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
}
