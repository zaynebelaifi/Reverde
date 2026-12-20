package com.reverde.recovery.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "planting_records")
public class PlantingRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    @JsonIgnore
    private RecoveryProject project;

    @Column(name = "species_id", nullable = false, length = 100)
    private String speciesId;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "planted_on", nullable = false)
    private LocalDate plantedOn;

    private Double latitude;
    private Double longitude;

    @Column(columnDefinition = "text")
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected PlantingRecord() {}

    public PlantingRecord(RecoveryProject project, String speciesId, int quantity, LocalDate plantedOn,
                          Double latitude, Double longitude, String notes, Instant createdAt) {
        this.project = project;
        this.speciesId = speciesId;
        this.quantity = quantity;
        this.plantedOn = plantedOn;
        this.latitude = latitude;
        this.longitude = longitude;
        this.notes = notes;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    @JsonProperty("projectId")
    public UUID getProjectId() { return project.getId(); }
    public String getSpeciesId() { return speciesId; }
    public int getQuantity() { return quantity; }
    public LocalDate getPlantedOn() { return plantedOn; }
    public Double getLatitude() { return latitude; }
    public Double getLongitude() { return longitude; }
    public String getNotes() { return notes; }
    public Instant getCreatedAt() { return createdAt; }

    public void updateDetails(String speciesId, int quantity, LocalDate plantedOn,
                              Double latitude, Double longitude, String notes) {
        this.speciesId = speciesId;
        this.quantity = quantity;
        this.plantedOn = plantedOn;
        this.latitude = latitude;
        this.longitude = longitude;
        this.notes = notes;
    }
}
