package com.reverde.firerisk.service;

import com.reverde.firerisk.entity.RiskLevel;
import com.reverde.firerisk.entity.RiskThreshold;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** The rules that turn a risk score into a risk level, and the checks that keep the thresholds consistent. */
public final class ThresholdRules {

    private ThresholdRules() {}

    /**
     * The level of a score: the threshold row whose range contains it (the highest level, if old data overlaps),
     * otherwise the default cut-offs (30, 55, 75) used when a score falls in a gap between the configured ranges.
     */
    public static RiskLevel levelFor(int score, List<RiskThreshold> thresholds) {
        RiskLevel match = null;
        for (RiskThreshold threshold : thresholds) {
            boolean inRange = score >= threshold.getMinimumScore() && score <= threshold.getMaximumScore();
            if (inRange && (match == null || threshold.getRiskLevel().ordinal() > match.ordinal())) {
                match = threshold.getRiskLevel();
            }
        }
        return match != null ? match : RuleBasedRiskCalculator.defaultLevel(score);
    }

    /**
     * A range must not overlap the range of another level, and the levels must keep their order:
     * LOW below MODERATE below HIGH below VERY_HIGH. {@code id} is the threshold being updated (null on create).
     */
    public static void check(Long id, RiskLevel level, int minimum, int maximum, List<RiskThreshold> existing) {
        for (RiskThreshold other : existing) {
            if (other.getId() != null && other.getId().equals(id)) {
                continue;
            }
            if (other.getRiskLevel() == level) {
                continue; // the same level twice is reported by the unique constraint
            }
            boolean mustBeBelow = level.ordinal() < other.getRiskLevel().ordinal();
            if (mustBeBelow && maximum >= other.getMinimumScore()) {
                throw conflict(level, "below", other);
            }
            if (!mustBeBelow && minimum <= other.getMaximumScore()) {
                throw conflict(level, "above", other);
            }
        }
    }

    private static ResponseStatusException conflict(RiskLevel level, String position, RiskThreshold other) {
        return new ResponseStatusException(HttpStatus.CONFLICT, "The " + level + " range must be " + position + " the "
                + other.getRiskLevel() + " range (" + other.getMinimumScore() + "-" + other.getMaximumScore()
                + "). Ranges must not overlap and must keep the order LOW, MODERATE, HIGH, VERY_HIGH.");
    }
}
