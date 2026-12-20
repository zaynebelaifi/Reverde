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

/** Immutable field observation for one planting record; later visits create later inspections. */
@Entity
@Table(name = "planting_inspections")
public class PlantingInspection {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "planting_record_id", nullable = false)
    @JsonIgnore
    private PlantingRecord plantingRecord;

    @Column(name = "inspected_on", nullable = false)
    private LocalDate inspectedOn;

    @Column(name = "inspected_quantity", nullable = false)
    private int inspectedQuantity;

    @Column(name = "alive_quantity", nullable = false)
    private int aliveQuantity;

    @Column(name = "dead_quantity", nullable = false)
    private int deadQuantity;

    @Column(columnDefinition = "text")
    private String notes;

    @Column(name = "inspector_id", length = 100)
    private String inspectorId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected PlantingInspection() { }

    public PlantingInspection(PlantingRecord plantingRecord, LocalDate inspectedOn, int inspectedQuantity,
                              int aliveQuantity, int deadQuantity, String notes, String inspectorId,
                              Instant createdAt) {
        this.plantingRecord = plantingRecord;
        this.inspectedOn = inspectedOn;
        this.inspectedQuantity = inspectedQuantity;
        this.aliveQuantity = aliveQuantity;
        this.deadQuantity = deadQuantity;
        this.notes = notes;
        this.inspectorId = inspectorId;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    @JsonProperty("plantingRecordId")
    public UUID getPlantingRecordId() { return plantingRecord.getId(); }
    public LocalDate getInspectedOn() { return inspectedOn; }
    public int getInspectedQuantity() { return inspectedQuantity; }
    public int getAliveQuantity() { return aliveQuantity; }
    public int getDeadQuantity() { return deadQuantity; }
    public String getNotes() { return notes; }
    public String getInspectorId() { return inspectorId; }
    public Instant getCreatedAt() { return createdAt; }
}
