package com.reverde.firerisk.dto;

import com.reverde.firerisk.entity.RiskLevel;
import java.time.Instant;

public record RiskAssessmentResponse(Long id, String forestZone, Integer riskScore, RiskLevel riskLevel,
        Instant assessedAt, Long weatherRecordId) {}