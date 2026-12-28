package com.agri.stress.domain.service;

import com.agri.stress.infrastructure.config.StressToleranceProperties;

/**
 * 生效耐受参数：暴露阈值与累积判定分钟数，供模型计算
 */
public class ResolvedTolerance {

    private final StressToleranceProperties.ToleranceProfile profile;

    public ResolvedTolerance(StressToleranceProperties.ToleranceProfile profile) {
        this.profile = profile;
    }

    public double threshold(String stressType) {
        switch (stressType) {
            case "HEAT":
                return profile.getHeatHigh();
            case "DROUGHT":
                return profile.getDroughtLow();
            case "HIGH_LIGHT":
                return profile.getHighLight();
            case "LOW_LIGHT":
                return profile.getLowLight();
            case "HUMID_STUFFY":
                return profile.getHumidHigh();
            default:
                return 0;
        }
    }

    public int warnMinutes(String stressType) {
        switch (stressType) {
            case "HEAT":
                return profile.getHeatWarnMinutes();
            case "DROUGHT":
                return profile.getDroughtWarnMinutes();
            case "HIGH_LIGHT":
                return profile.getHighLightWarnMinutes();
            case "LOW_LIGHT":
                return profile.getLowLightWarnMinutes();
            case "HUMID_STUFFY":
                return profile.getHumidWarnMinutes();
            default:
                return 60;
        }
    }

    public int severeMinutes(String stressType) {
        switch (stressType) {
            case "HEAT":
                return profile.getHeatSevereMinutes();
            case "DROUGHT":
                return profile.getDroughtSevereMinutes();
            case "HIGH_LIGHT":
                return profile.getHighLightSevereMinutes();
            case "LOW_LIGHT":
                return profile.getLowLightSevereMinutes();
            case "HUMID_STUFFY":
                return profile.getHumidSevereMinutes();
            default:
                return 180;
        }
    }

    public String crop() {
        return profile.getCrop();
    }

    public String stage() {
        return profile.getStage();
    }
}
