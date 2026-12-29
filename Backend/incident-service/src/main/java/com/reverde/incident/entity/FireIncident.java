package com.reverde.incident.entity;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "fire_incidents")
@Schema(description = "A fire incident")
public class FireIncident {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Schema(description = "Incident id", example = "25")
    private Long id;

    @Column(name = "forest_zone_id", nullable = false)
    @Schema(description = "Forest zone id, from Forest & Biodiversity", example = "7")
    private Long forestZoneId;

    @Column(name = "fire_date", nullable = false)
    @Schema(description = "Day of the fire, not in the future", example = "2026-12-28")
    private LocalDate fireDate;

    @Column(nullable = false)
    @Schema(description = "Latitude, in Tunisia: 30.2 to 37.6", example = "36.7775")
    private Double latitude;

    @Column(nullable = false)
    @Schema(description = "Longitude, in Tunisia: 7.5 to 11.6", example = "8.6880")
    private Double longitude;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 16)
    @Schema(description = "REPORTED, then VERIFIED, then CLOSED", example = "REPORTED")
    private IncidentStatus status = IncidentStatus.REPORTED;

    @Column(name = "reported_by", length = 64)
    @Schema(description = "Keycloak id of the reporter")
    private String reportedBy;

    @Column(name = "reporter_name", length = 100)
    @Schema(description = "Name of the reporter", example = "Lou")
    private String reporterName;

    public FireIncident() {
    }

    public FireIncident(Long forestZoneId, LocalDate fireDate, Double latitude, Double longitude) {
        this.forestZoneId = forestZoneId;
        this.fireDate = fireDate;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public Long getId() {
        return id;
    }

    public String getReportedBy() {
        return reportedBy;
    }

    public void setReportedBy(String reportedBy) {
        this.reportedBy = reportedBy;
    }

    public String getReporterName() {
        return reporterName;
    }

    public void setReporterName(String reporterName) {
        this.reporterName = reporterName;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getForestZoneId() {
        return forestZoneId;
    }

    public void setForestZoneId(Long forestZoneId) {
        this.forestZoneId = forestZoneId;
    }

    public LocalDate getFireDate() {
        return fireDate;
    }

    public void setFireDate(LocalDate fireDate) {
        this.fireDate = fireDate;
    }

    public Double getLatitude() {
        return latitude;
    }

    public void setLatitude(Double latitude) {
        this.latitude = latitude;
    }

    public Double getLongitude() {
        return longitude;
    }

    public void setLongitude(Double longitude) {
        this.longitude = longitude;
    }

    public IncidentStatus getStatus() {
        return status;
    }

    public void setStatus(IncidentStatus status) {
        this.status = status;
    }
}
