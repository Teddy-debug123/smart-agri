package com.agri.suitability.domain.model;

import java.math.BigDecimal;

/**
 * 适宜性等级值对象：EXCELLENT(>=85) GOOD(>=70) FAIR(>=55) POOR(<55)
 */
public enum Grade {

    EXCELLENT("高度适宜", 85),
    GOOD("适宜", 70),
    FAIR("勉强适宜", 55),
    POOR("不适宜", 0);

    private final String label;
    private final int threshold;

    Grade(String label, int threshold) {
        this.label = label;
        this.threshold = threshold;
    }

    public String getLabel() {
        return label;
    }

    public int getThreshold() {
        return threshold;
    }

    public static Grade fromScore(BigDecimal score) {
        double v = score == null ? 0 : score.doubleValue();
        if (v >= EXCELLENT.threshold) {
            return EXCELLENT;
        }
        if (v >= GOOD.threshold) {
            return GOOD;
        }
        if (v >= FAIR.threshold) {
            return FAIR;
        }
        return POOR;
    }

    /**
     * 等级映射种植区划类型
     */
    public String toZoneType() {
        switch (this) {
            case EXCELLENT:
                return "OPTIMAL";
            case GOOD:
                return "SUITABLE";
            case FAIR:
                return "MARGINAL";
            default:
                return "UNSUITABLE";
        }
    }
}
