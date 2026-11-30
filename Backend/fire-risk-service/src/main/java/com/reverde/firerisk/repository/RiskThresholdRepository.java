package com.reverde.firerisk.repository;

import com.reverde.firerisk.entity.RiskThreshold;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RiskThresholdRepository extends JpaRepository<RiskThreshold, Long> {}