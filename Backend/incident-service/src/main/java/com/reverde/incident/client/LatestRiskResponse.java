package com.reverde.incident.client;

import java.time.Instant;

public record LatestRiskResponse(Long id, Long forestZoneId, String riskLevel, Integer riskScore, Instant assessedAt) {}
