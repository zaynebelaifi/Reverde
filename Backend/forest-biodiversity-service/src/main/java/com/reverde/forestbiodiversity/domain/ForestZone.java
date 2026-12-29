package com.reverde.forestbiodiversity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "forest_zone")
public class ForestZone {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 120) private String name;
    @Column(nullable = false, length = 100) private String governorate;
    private Double latitude;
    private Double longitude;
    @Column(nullable = false, length = 80) private String source = "USER";
    @Column(name = "source_id", nullable = false, length = 160) private String sourceId = UUID.randomUUID().toString();

    protected ForestZone() {}
    public ForestZone(String name, String governorate, Double latitude, Double longitude) {
        this.name = name; this.governorate = governorate; this.latitude = latitude; this.longitude = longitude;
    }
    public void update(String name, String governorate, Double latitude, Double longitude) {
        this.name = name; this.governorate = governorate; this.latitude = latitude; this.longitude = longitude;
    }
    public Long getId() { return id; }
    public String getName() { return name; }
    public String getGovernorate() { return governorate; }
    public Double getLatitude() { return latitude; }
    public Double getLongitude() { return longitude; }
    public String getSource() { return source; }
    public String getSourceId() { return sourceId; }
}
