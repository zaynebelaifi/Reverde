package com.reverde.forestbiodiversity.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "forest_species", uniqueConstraints = @UniqueConstraint(columnNames = {"forest_zone_id", "species_id"}))
public class ForestSpecies {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "forest_zone_id", nullable = false)
    private ForestZone forestZone;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "species_id", nullable = false)
    private Species species;

    protected ForestSpecies() {}
    public ForestSpecies(ForestZone forestZone, Species species) { this.forestZone = forestZone; this.species = species; }
    public Long getId() { return id; }
    public ForestZone getForestZone() { return forestZone; }
    public Species getSpecies() { return species; }
}
