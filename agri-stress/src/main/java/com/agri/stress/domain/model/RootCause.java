package com.agri.stress.domain.model;

/**
 * 根因溯源：自然天气导致 / 调控设备未动作 / 两者叠加 / 未知
 */
public enum RootCause {

    NATURAL_WEATHER("自然天气"),
    DEVICE_INACTIVE("调控设备未动作"),
    MIXED("天气与设备叠加"),
    UNKNOWN("待人工核实");

    private final String label;

    RootCause(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static RootCause of(String code) {
        for (RootCause c : values()) {
            if (c.name().equalsIgnoreCase(String.valueOf(code))) {
                return c;
            }
        }
        return UNKNOWN;
    }
}
