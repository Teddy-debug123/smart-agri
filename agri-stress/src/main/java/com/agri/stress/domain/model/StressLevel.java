package com.agri.stress.domain.model;

/**
 * 胁迫等级：区分瞬时超限与持续累积伤害
 */
public enum StressLevel {

    NONE(0, "正常"),
    LOW(1, "轻度"),
    MEDIUM(2, "中度"),
    HIGH(3, "重度");

    private final int severity;
    private final String label;

    StressLevel(int severity, String label) {
        this.severity = severity;
        this.label = label;
    }

    public int getSeverity() {
        return severity;
    }

    public String getLabel() {
        return label;
    }

    public static StressLevel of(String code) {
        for (StressLevel l : values()) {
            if (l.name().equalsIgnoreCase(String.valueOf(code))) {
                return l;
            }
        }
        return NONE;
    }

    public static StressLevel max(StressLevel a, StressLevel b) {
        if (a == null) {
            return b == null ? NONE : b;
        }
        return b == null || a.severity >= b.severity ? a : b;
    }
}
