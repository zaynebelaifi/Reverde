package com.reverde.firerisk.dto;

import com.reverde.firerisk.entity.RiskLevel;

public record RiskThresholdResponse(Long id, RiskLevel riskLevel, Integer minimumScore, Integer maximumScore) {}