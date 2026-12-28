package com.agri.stress.domain.service;

import com.agri.stress.infrastructure.config.StressToleranceProperties;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 耐受参数目录：内置默认值 + Nacos 配置覆盖，按「作物 + 生育期」合成
 */
@Service
public class ToleranceCatalog {

    /** 五类胁迫的默认耐受参数（作物未登记时兜底） */
    private static final StressToleranceProperties.ToleranceProfile DEFAULT = defaultProfile();

    private final StressToleranceProperties properties;

    public ToleranceCatalog(StressToleranceProperties properties) {
        this.properties = properties;
    }

    /**
     * 解析作物 + 生育期耐受参数：优先精确匹配，其次作物 DEFAULT，最后内置默认
     */
    public ResolvedTolerance resolve(String cropName, String growthStage) {
        String crop = cropName == null || cropName.trim().isEmpty() ? "通用" : cropName.trim();
        String stage = growthStage == null || growthStage.trim().isEmpty() ? "DEFAULT" : growthStage.trim();
        StressToleranceProperties.ToleranceProfile base = find(crop, "DEFAULT");
        StressToleranceProperties.ToleranceProfile exact = find(crop, stage);
        StressToleranceProperties.ToleranceProfile effective = merge(base, exact);
        return new ResolvedTolerance(effective);
    }

    private StressToleranceProperties.ToleranceProfile find(String crop, String stage) {
        for (StressToleranceProperties.ToleranceProfile p : properties.getToleranceProfiles()) {
            if (crop.equals(p.getCrop()) && stage.equalsIgnoreCase(p.getStage())) {
                return p;
            }
        }
        return null;
    }

    private StressToleranceProperties.ToleranceProfile merge(StressToleranceProperties.ToleranceProfile base,
                                                             StressToleranceProperties.ToleranceProfile override) {
        StressToleranceProperties.ToleranceProfile result = base == null ? copy(DEFAULT) : copy(base);
        if (override != null) {
            result.setHeatHigh(override.getHeatHigh());
            result.setHeatWarnMinutes(override.getHeatWarnMinutes());
            result.setHeatSevereMinutes(override.getHeatSevereMinutes());
            result.setDroughtLow(override.getDroughtLow());
            result.setDroughtWarnMinutes(override.getDroughtWarnMinutes());
            result.setDroughtSevereMinutes(override.getDroughtSevereMinutes());
            result.setHighLight(override.getHighLight());
            result.setHighLightWarnMinutes(override.getHighLightWarnMinutes());
            result.setHighLightSevereMinutes(override.getHighLightSevereMinutes());
            result.setLowLight(override.getLowLight());
            result.setLowLightWarnMinutes(override.getLowLightWarnMinutes());
            result.setLowLightSevereMinutes(override.getLowLightSevereMinutes());
            result.setHumidHigh(override.getHumidHigh());
            result.setHumidWarnMinutes(override.getHumidWarnMinutes());
            result.setHumidSevereMinutes(override.getHumidSevereMinutes());
        }
        return result;
    }

    private StressToleranceProperties.ToleranceProfile copy(StressToleranceProperties.ToleranceProfile src) {
        StressToleranceProperties.ToleranceProfile p = new StressToleranceProperties.ToleranceProfile();
        p.setCrop(src.getCrop());
        p.setStage(src.getStage());
        p.setHeatHigh(src.getHeatHigh());
        p.setHeatWarnMinutes(src.getHeatWarnMinutes());
        p.setHeatSevereMinutes(src.getHeatSevereMinutes());
        p.setDroughtLow(src.getDroughtLow());
        p.setDroughtWarnMinutes(src.getDroughtWarnMinutes());
        p.setDroughtSevereMinutes(src.getDroughtSevereMinutes());
        p.setHighLight(src.getHighLight());
        p.setHighLightWarnMinutes(src.getHighLightWarnMinutes());
        p.setHighLightSevereMinutes(src.getHighLightSevereMinutes());
        p.setLowLight(src.getLowLight());
        p.setLowLightWarnMinutes(src.getLowLightWarnMinutes());
        p.setLowLightSevereMinutes(src.getLowLightSevereMinutes());
        p.setHumidHigh(src.getHumidHigh());
        p.setHumidWarnMinutes(src.getHumidWarnMinutes());
        p.setHumidSevereMinutes(src.getHumidSevereMinutes());
        return p;
    }

    private static StressToleranceProperties.ToleranceProfile defaultProfile() {
        StressToleranceProperties.ToleranceProfile p = new StressToleranceProperties.ToleranceProfile();
        p.setCrop("通用");
        p.setStage("DEFAULT");
        return p;
    }

    /**
     * 对外展示的生效参数快照
     */
    public Map<String, Object> describe() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("realtimeLookbackHours", properties.getRealtimeLookbackHours());
        map.put("retroMaxHours", properties.getRetroMaxHours());
        map.put("dirtyMaxJumpRatio", properties.getDirtyMaxJumpRatio());
        map.put("dirtyMinValidSamples", properties.getDirtyMinValidSamples());
        map.put("degradeToThreshold", properties.isDegradeToThreshold());
        map.put("profiles", properties.getToleranceProfiles());
        return map;
    }
}
