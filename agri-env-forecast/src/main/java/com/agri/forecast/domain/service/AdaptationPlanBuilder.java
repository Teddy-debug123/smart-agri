package com.agri.forecast.domain.service;

import com.agri.forecast.domain.model.ForecastPlan;
import com.agri.forecast.domain.model.StressPrecheck;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 调控预案生成：保守 / 节能 / 优先保作物 三套可切换方案
 */
@Slf4j
@Service
public class AdaptationPlanBuilder {

    private final ObjectMapper objectMapper;

    public AdaptationPlanBuilder(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public List<ForecastPlan> build(Long taskId, Long parcelId, List<StressPrecheck> prechecks, String riskLevel) {
        List<String> riskTypes = prechecks.stream().map(StressPrecheck::getStressType).distinct().collect(Collectors.toList());
        boolean heat = riskTypes.contains("HEAT") || riskTypes.contains("HIGH_LIGHT");
        boolean humid = riskTypes.contains("HUMID_STUFFY");
        boolean drought = riskTypes.contains("DROUGHT");
        boolean lowLight = riskTypes.contains("LOW_LIGHT");

        List<ForecastPlan> plans = new ArrayList<>();
        plans.add(plan(taskId, parcelId, "CONSERVATIVE", "保守预案 · 平稳过渡", riskLevel,
                actions(heat, humid, drought, lowLight, 1), "温湿度波动收窄 30%，能耗中等，适合昼夜温差大的天气"));
        plans.add(plan(taskId, parcelId, "ENERGY_SAVING", "节能预案 · 夜间通风错峰", riskLevel,
                actions(heat, humid, drought, lowLight, 0), "优先利用夜间自然冷量，预计降低风机能耗约 25%"));
        plans.add(plan(taskId, parcelId, "CROP_FIRST", "优先保作物 · 全天候保障", riskLevel,
                actions(heat, humid, drought, lowLight, 2), "最大限度压制胁迫窗口，能耗最高，适合花期/膨果期"));
        return plans;
    }

    private ForecastPlan plan(Long taskId, Long parcelId, String type, String title, String riskLevel,
                              List<Map<String, Object>> actions, String effect) {
        ForecastPlan p = new ForecastPlan();
        p.setTaskId(taskId);
        p.setParcelId(parcelId);
        p.setPlanType(type);
        p.setTitle(title);
        p.setRiskLevel(riskLevel);
        p.setActionsJson(write(actions));
        p.setExpectedEffect(effect);
        p.setStatus("DRAFT");
        p.setCreateTime(LocalDateTime.now());
        return p;
    }

    /**
     * @param intensity 0-节能 1-保守 2-全力
     */
    private List<Map<String, Object>> actions(boolean heat, boolean humid, boolean drought, boolean lowLight,
                                              int intensity) {
        List<Map<String, Object>> actions = new ArrayList<>();
        if (heat || humid) {
            actions.add(action("FAN", "ON", intensity == 0 ? "05:00-08:00,20:00-23:00"
                    : intensity == 1 ? "08:00-18:00" : "07:00-20:00", "环流通风"));
        }
        if (heat) {
            actions.add(action("SHADE", "ON", intensity == 0 ? "12:00-14:00"
                    : intensity == 1 ? "11:00-15:00" : "10:00-16:00", intensity == 2 ? "50%" : "30%"));
        }
        if (drought || heat) {
            actions.add(action("IRRIGATION", "ON", intensity == 0 ? "06:00 / 45min"
                    : intensity == 1 ? "06:00 / 30min + 16:00 / 30min" : "06:00 / 20min × 3", "少量多次滴灌"));
        }
        if (lowLight) {
            actions.add(action("LIGHT", "ON", intensity == 2 ? "05:00-08:00,17:00-20:00" : "06:00-08:00", "红蓝补光"));
        }
        if (actions.isEmpty()) {
            actions.add(action("FAN", "ON", "10:00-16:00", "维持基础通风"));
        }
        return actions;
    }

    private Map<String, Object> action(String deviceType, String action, String window, String note) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("deviceType", deviceType);
        map.put("action", action);
        map.put("window", window);
        map.put("note", note);
        return map;
    }

    private String write(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return "[]";
        }
    }

    public List<String> riskTypes(List<StressPrecheck> prechecks) {
        return prechecks.stream().map(StressPrecheck::getStressType).distinct().collect(Collectors.toList());
    }

    public String highestLevel(List<StressPrecheck> prechecks) {
        return prechecks.stream().map(StressPrecheck::getStressLevel)
                .max((a, b) -> Integer.compare(rank(a), rank(b))).orElse("NONE");
    }

    private int rank(String level) {
        return Arrays.asList("NONE", "LOW", "MEDIUM", "HIGH").indexOf(level == null ? "NONE" : level);
    }
}
