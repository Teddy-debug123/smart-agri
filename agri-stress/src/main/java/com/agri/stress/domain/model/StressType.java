package com.agri.stress.domain.model;

/**
 * 五类作物环境胁迫：高温、干旱、强光、弱光、高湿闷棚
 */
public enum StressType {

    HEAT("高温", "TEMP", true),
    DROUGHT("干旱", "SOIL_MOISTURE", false),
    HIGH_LIGHT("强光", "LIGHT", true),
    LOW_LIGHT("弱光", "LIGHT", false),
    HUMID_STUFFY("高湿闷棚", "HUMIDITY", true);

    private final String label;
    private final String metricCode;
    /** true 表示超上限触发，false 表示低于下限触发 */
    private final boolean upperBound;

    StressType(String label, String metricCode, boolean upperBound) {
        this.label = label;
        this.metricCode = metricCode;
        this.upperBound = upperBound;
    }

    public String getLabel() {
        return label;
    }

    public String getMetricCode() {
        return metricCode;
    }

    public boolean isUpperBound() {
        return upperBound;
    }

    public static StressType of(String code) {
        for (StressType t : values()) {
            if (t.name().equalsIgnoreCase(code)) {
                return t;
            }
        }
        return null;
    }
}
