package com.reverde.forestbiodiversity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "species")
public class Species {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "common_name", nullable = false, length = 120) private String commonName;
    @Column(name = "scientific_name", nullable = false, unique = true, length = 160) private String scientificName;
    @Column(nullable = false, length = 60) private String type;
    @Column(nullable = false, length = 80) private String source = "USER";
    @Column(name = "source_id", nullable = false, length = 160) private String sourceId = UUID.randomUUID().toString();

    protected Species() {}
    public Species(String commonName, String scientificName, String type) {
        this.commonName = commonName; this.scientificName = scientificName; this.type = type;
    }
    public void update(String commonName, String scientificName, String type) {
        this.commonName = commonName; this.scientificName = scientificName; this.type = type;
    }
    public Long getId() { return id; }
    public String getCommonName() { return commonName; }
    public String getScientificName() { return scientificName; }
    public String getType() { return type; }
    public String getSource() { return source; }
    public String getSourceId() { return sourceId; }
}
