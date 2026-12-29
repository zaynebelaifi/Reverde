package com.reverde.firerisk.entity;

/** Where a risk assessment came from: an officer typed it, Analytics calculated it, or the local rules did. */
public enum RiskAssessmentSource {
    MANUAL,
    ANALYTICS,
    RULES
}
