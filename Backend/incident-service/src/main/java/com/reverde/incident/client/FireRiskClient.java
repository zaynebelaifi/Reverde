package com.reverde.incident.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "fire-risk-service", contextId = "fireRiskClient")
public interface FireRiskClient {
    @GetMapping("/risk-assessments/latest")
    LatestRiskResponse latest(@RequestParam("forestZoneId") Long forestZoneId);
}
