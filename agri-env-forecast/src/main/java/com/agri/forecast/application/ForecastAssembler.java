package com.agri.forecast.application;

import com.agri.forecast.domain.model.ForecastPlan;
import com.agri.forecast.domain.model.ForecastSeries;
import com.agri.forecast.domain.model.ForecastTask;
import com.agri.forecast.domain.model.StressPrecheck;
import com.agri.forecast.domain.service.ForecastPoint;
import com.agri.forecast.interfaces.dto.TaskVO;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 推演领域对象 → 视图对象 装配器
 */
public final class ForecastAssembler {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Map<String, String> METRIC_NAME = new LinkedHashMap<>();
    private static final Map<String, String> METRIC_UNIT = new LinkedHashMap<>();
    private static final Map<String, String> STRESS_LABEL = new LinkedHashMap<>();
    private static final Map<String, String> PLAN_LABEL = new LinkedHashMap<>();

    static {
        METRIC_NAME.put("TEMP", "空气温度");
        METRIC_NAME.put("HUMIDITY", "空气湿度");
        METRIC_NAME.put("SOIL_MOISTURE", "土壤湿度");
        METRIC_NAME.put("LIGHT", "光照强度");
        METRIC_UNIT.put("TEMP", "℃");
        METRIC_UNIT.put("HUMIDITY", "%");
        METRIC_UNIT.put("SOIL_MOISTURE", "%");
        METRIC_UNIT.put("LIGHT", "lux");
        STRESS_LABEL.put("HEAT", "高温");
        STRESS_LABEL.put("DROUGHT", "干旱");
        STRESS_LABEL.put("HIGH_LIGHT", "强光");
        STRESS_LABEL.put("LOW_LIGHT", "弱光");
        STRESS_LABEL.put("HUMID_STUFFY", "高湿闷棚");
        PLAN_LABEL.put("CONSERVATIVE", "保守");
        PLAN_LABEL.put("ENERGY_SAVING", "节能");
        PLAN_LABEL.put("CROP_FIRST", "优先保作物");
    }

    private ForecastAssembler() {
    }

    public static TaskVO toVO(ForecastTask task, List<ForecastSeries> series, List<StressPrecheck> prechecks,
                              List<ForecastPlan> plans) {
        TaskVO vo = new TaskVO();
        vo.setId(task.getId());
        vo.setTaskNo(task.getTaskNo());
        vo.setParcelId(task.getParcelId());
        vo.setHorizonHours(task.getHorizonHours());
        vo.setScenario(task.getScenario());
        vo.setStatus(task.getStatus());
        vo.setProgress(task.getProgress());
        vo.setConfidenceLevel(task.getConfidenceLevel());
        vo.setDegradeMode(task.getDegradeMode());
        vo.setQueuedAt(task.getQueuedAt());
        vo.setStartedAt(task.getStartedAt());
        vo.setFinishedAt(task.getFinishedAt());
        vo.setErrorMsg(task.getErrorMsg());
        vo.setSummary(parseMap(task.getResultJson()));

        Map<String, List<ForecastSeries>> grouped = new LinkedHashMap<>();
        for (ForecastSeries s : series) {
            grouped.computeIfAbsent(s.getMetricCode(), k -> new ArrayList<>()).add(s);
        }
        List<TaskVO.Channel> channels = new ArrayList<>();
        for (Map.Entry<String, List<ForecastSeries>> entry : grouped.entrySet()) {
            TaskVO.Channel channel = new TaskVO.Channel();
            channel.setMetricCode(entry.getKey());
            channel.setMetricName(METRIC_NAME.getOrDefault(entry.getKey(), entry.getKey()));
            channel.setUnit(METRIC_UNIT.getOrDefault(entry.getKey(), ""));
            channel.setPoints(entry.getValue().stream().map(s -> {
                ForecastPoint p = new ForecastPoint();
                p.setMetricCode(s.getMetricCode());
                p.setTime(s.getForecastTime());
                p.setValue(s.getValue());
                p.setLowerBound(s.getLowerBound());
                p.setUpperBound(s.getUpperBound());
                p.setConfidence(s.getConfidence());
                p.setSource(s.getSource());
                return p;
            }).collect(Collectors.toList()));
            channels.add(channel);
        }
        vo.setChannels(channels);
        vo.setPrechecks(prechecks.stream().map(p -> {
            TaskVO.PrecheckVO pv = new TaskVO.PrecheckVO();
            pv.setStressType(p.getStressType());
            pv.setStressTypeLabel(STRESS_LABEL.getOrDefault(p.getStressType(), p.getStressType()));
            pv.setStressLevel(p.getStressLevel());
            pv.setProbability(p.getProbability() == null ? null : p.getProbability().doubleValue());
            pv.setStart(p.getWindowStart());
            pv.setEnd(p.getWindowEnd());
            pv.setRootCause(p.getRootCause());
            return pv;
        }).collect(Collectors.toList()));
        vo.setPlans(plans.stream().map(ForecastAssembler::toPlanVO).collect(Collectors.toList()));
        if ("DONE".equals(task.getStatus()) && (task.getResultJson() == null || task.getResultJson().isEmpty())) {
            vo.setAnchor(series.isEmpty() ? null : series.get(0).getForecastTime().minusHours(1));
        }
        return vo;
    }

    public static TaskVO.PlanVO toPlanVO(ForecastPlan plan) {
        TaskVO.PlanVO vo = new TaskVO.PlanVO();
        vo.setId(plan.getId());
        vo.setPlanType(plan.getPlanType());
        vo.setPlanTypeLabel(PLAN_LABEL.getOrDefault(plan.getPlanType(), plan.getPlanType()));
        vo.setTitle(plan.getTitle());
        vo.setRiskLevel(plan.getRiskLevel());
        vo.setActions(parseActions(plan.getActionsJson()));
        vo.setExpectedEffect(plan.getExpectedEffect());
        vo.setStatus(plan.getStatus());
        vo.setAppliedAt(plan.getAppliedAt());
        return vo;
    }

    private static Map<String, Object> parseMap(String json) {
        if (json == null || json.isEmpty()) {
            return new LinkedHashMap<>();
        }
        try {
            return MAPPER.readValue(json, new TypeReference<Map<String, Object>>() {
            });
        } catch (Exception e) {
            return new LinkedHashMap<>();
        }
    }

    private static List<Map<String, Object>> parseActions(String json) {
        if (json == null || json.isEmpty()) {
            return new ArrayList<>();
        }
        try {
            return MAPPER.readValue(json, new TypeReference<List<Map<String, Object>>>() {
            });
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    public static List<String> riskTypes(List<StressPrecheck> prechecks) {
        return prechecks.stream().map(StressPrecheck::getStressType).distinct().collect(Collectors.toList());
    }

    public static String planTypeLabel(String type) {
        return PLAN_LABEL.getOrDefault(type, type);
    }

    public static String stressLabel(String type) {
        return STRESS_LABEL.getOrDefault(type, type);
    }

    public static int severity(String level) {
        return Arrays.asList("NONE", "LOW", "MEDIUM", "HIGH").indexOf(level == null ? "NONE" : level);
    }
}
