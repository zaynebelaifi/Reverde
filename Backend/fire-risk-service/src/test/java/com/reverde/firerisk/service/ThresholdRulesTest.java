package com.reverde.firerisk.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.reverde.firerisk.entity.RiskLevel;
import com.reverde.firerisk.entity.RiskThreshold;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class ThresholdRulesTest {

    private static RiskThreshold row(RiskLevel level, int minimum, int maximum) {
        RiskThreshold threshold = new RiskThreshold();
        threshold.setRiskLevel(level);
        threshold.setMinimumScore(minimum);
        threshold.setMaximumScore(maximum);
        return threshold;
    }

    private final List<RiskThreshold> configured = List.of(
            row(RiskLevel.LOW, 0, 29), row(RiskLevel.MODERATE, 30, 54),
            row(RiskLevel.HIGH, 55, 74), row(RiskLevel.VERY_HIGH, 75, 100));

    @Test
    void theConfiguredRangeDecidesTheLevel() {
        assertEquals(RiskLevel.LOW, ThresholdRules.levelFor(29, configured));
        assertEquals(RiskLevel.MODERATE, ThresholdRules.levelFor(30, configured));
        assertEquals(RiskLevel.VERY_HIGH, ThresholdRules.levelFor(100, configured));
    }

    @Test
    void withoutThresholdsTheDefaultCutoffsApply() {
        assertEquals(RiskLevel.LOW, ThresholdRules.levelFor(10, List.of()));
        assertEquals(RiskLevel.HIGH, ThresholdRules.levelFor(60, List.of()));
        assertEquals(RiskLevel.VERY_HIGH, ThresholdRules.levelFor(81, List.of()));
    }

    @Test
    void overlappingOldDataResolvesToTheHighestLevel() {
        List<RiskThreshold> overlapping = List.of(row(RiskLevel.LOW, 0, 60), row(RiskLevel.HIGH, 50, 100));
        assertEquals(RiskLevel.HIGH, ThresholdRules.levelFor(55, overlapping));
    }

    @Test
    void aNonOverlappingRangeInTheRightOrderIsAccepted() {
        assertDoesNotThrow(() -> ThresholdRules.check(null, RiskLevel.MODERATE, 30, 54,
                List.of(row(RiskLevel.LOW, 0, 29), row(RiskLevel.HIGH, 55, 74))));
    }

    @Test
    void anOverlapIsRefusedWith409() {
        ResponseStatusException exception = assertThrows(ResponseStatusException.class, () ->
                ThresholdRules.check(null, RiskLevel.HIGH, 50, 100, List.of(row(RiskLevel.LOW, 0, 60))));
        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        assertTrue(exception.getReason().contains("LOW"));
    }

    @Test
    void theOrderOfTheLevelsIsEnforced() {
        // LOW cannot sit above MODERATE.
        assertThrows(ResponseStatusException.class, () ->
                ThresholdRules.check(null, RiskLevel.LOW, 70, 100, List.of(row(RiskLevel.MODERATE, 30, 54))));
        // VERY_HIGH cannot sit below HIGH.
        assertThrows(ResponseStatusException.class, () ->
                ThresholdRules.check(null, RiskLevel.VERY_HIGH, 0, 20, List.of(row(RiskLevel.HIGH, 55, 74))));
    }

    @Test
    void updatingARowIgnoresItsOwnOldRange() {
        RiskThreshold moderate = row(RiskLevel.MODERATE, 30, 54);
        assertDoesNotThrow(() -> ThresholdRules.check(null, RiskLevel.MODERATE, 30, 60, List.of(moderate)));
    }
}
