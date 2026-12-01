package com.reverde.firerisk.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "risk_assessments")
public class RiskAssessment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "forest_zone", nullable = false, length = 120)
    private String forestZone;

    @Column(name = "risk_score", nullable = false)
    private Integer riskScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_level", nullable = false, length = 20)
    private RiskLevel riskLevel;

    @Column(name = "assessed_at", nullable = false)
    private Instant assessedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "weather_record_id")
    private WeatherRecord weatherRecord;

    public RiskAssessment() {}

    public Long getId() { return id; }
    public String getForestZone() { return forestZone; }
    public void setForestZone(String forestZone) { this.forestZone = forestZone; }
    public Integer getRiskScore() { return riskScore; }
    public void setRiskScore(Integer riskScore) { this.riskScore = riskScore; }
    public RiskLevel getRiskLevel() { return riskLevel; }
    public void setRiskLevel(RiskLevel riskLevel) { this.riskLevel = riskLevel; }
    public Instant getAssessedAt() { return assessedAt; }
    public void setAssessedAt(Instant assessedAt) { this.assessedAt = assessedAt; }
    public WeatherRecord getWeatherRecord() { return weatherRecord; }
    public void setWeatherRecord(WeatherRecord weatherRecord) { this.weatherRecord = weatherRecord; }
}