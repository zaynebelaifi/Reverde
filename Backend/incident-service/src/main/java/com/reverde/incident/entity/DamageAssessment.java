package com.reverde.incident.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "damage_assessments")
public class DamageAssessment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Follow the current domain diagram's incidentId reference.
    @Column(name = "incident_id", nullable = false)
    private Long incidentId;

    @Column(name = "burned_area_ha", nullable = false)
    private Double burnedAreaHa;

    @Column(nullable = false)
    private String severity;

    @Column(length = 4000)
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
