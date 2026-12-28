package com.agri.suitability.domain.model;

/**
 * 风险等级值对象：LOW < MEDIUM < HIGH < CRITICAL
 */
public enum RiskLevel {

    LOW("低风险", 1),
    MEDIUM("中风险", 2),
    HIGH("高风险", 3),
    CRITICAL("严重风险", 4);

    private final String label;
    private final int severity;

    RiskLevel(String label, int severity) {
        this.label = label;
        this.severity = severity;
    }

    public String getLabel() {
        return label;
    }

    public int getSeverity() {
        return severity;
    }

    public static RiskLevel max(RiskLevel a, RiskLevel b) {
        if (a == null) {
            return b;
        }
        if (b == null) {
            return a;
        }
        return a.severity >= b.severity ? a : b;
    }

    public static RiskLevel of(String code) {
        for (RiskLevel level : values()) {
            if (level.name().equalsIgnoreCase(code)) {
                return level;
            }
        }
        return LOW;
    }
}
