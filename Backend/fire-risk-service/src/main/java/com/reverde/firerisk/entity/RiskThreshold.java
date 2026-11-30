package com.reverde.firerisk.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "risk_thresholds", uniqueConstraints = @UniqueConstraint(name = "uk_risk_threshold_level", columnNames = "risk_level"))
public class RiskThreshold {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_level", nullable = false, length = 20)
    private RiskLevel riskLevel;

    @Column(name = "minimum_score", nullable = false)
    private Integer minimumScore;

    @Column(name = "maximum_score", nullable = false)
    private Integer maximumScore;

    public RiskThreshold() {}

    public Long getId() { return id; }
    public RiskLevel getRiskLevel() { return riskLevel; }
    public void setRiskLevel(RiskLevel riskLevel) { this.riskLevel = riskLevel; }
    public Integer getMinimumScore() { return minimumScore; }
    public void setMinimumScore(Integer minimumScore) { this.minimumScore = minimumScore; }
    public Integer getMaximumScore() { return maximumScore; }
    public void setMaximumScore(Integer maximumScore) { this.maximumScore = maximumScore; }
}