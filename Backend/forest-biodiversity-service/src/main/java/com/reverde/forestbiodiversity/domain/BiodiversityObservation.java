package com.reverde.forestbiodiversity.domain;

import java.time.LocalDateTime;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "biodiversity_observation")
public class BiodiversityObservation {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "forest_zone_id", nullable = false)
    private ForestZone forestZone;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "species_id", nullable = false)
    private Species species;
    @Column(name = "observed_at", nullable = false) private LocalDateTime observedAt;
    @Column(length = 1000) private String notes;

    protected BiodiversityObservation() {}
    public BiodiversityObservation(ForestZone forestZone, Species species, LocalDateTime observedAt, String notes) {
        this.forestZone = forestZone; this.species = species; this.observedAt = observedAt; this.notes = notes;
    }
    public Long getId() { return id; }
    public ForestZone getForestZone() { return forestZone; }
    public Species getSpecies() { return species; }
    public LocalDateTime getObservedAt() { return observedAt; }
    public String getNotes() { return notes; }
}
