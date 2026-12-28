package com.agri.stress.domain.service;

import com.agri.stress.domain.model.RootCause;
import com.agri.stress.domain.model.StressLevel;
import com.agri.stress.domain.model.StressType;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 作物生理累积胁迫模型：
 * 1) 区分瞬时超限（单点越界幅度）与持续累积伤害（累计超限分钟数加权的累积指数）；
 * 2) 识别高温、干旱、强光、弱光、高湿闷棚五类胁迫；
 * 3) 脏数据甄别：越界量程、相邻跳变过大、样本量不足的序列降级为漂移噪声；
 * 4) 根因溯源：自然天气驱动 / 调控设备未动作 / 两者叠加。
 */
@Service
public class AccumulatedStressEngine {

    /** 各指标有效量程，用于脏数据甄别 */
    private static final Map<String, double[]> VALID_RANGE = new LinkedHashMap<>();

    static {
        VALID_RANGE.put("TEMP", new double[]{-40, 80});
        VALID_RANGE.put("HUMIDITY", new double[]{0, 100});
        VALID_RANGE.put("SOIL_MOISTURE", new double[]{0, 100});
        VALID_RANGE.put("LIGHT", new double[]{0, 200000});
    }

    private final double maxJumpRatio;
    private final int minValidSamples;

    public AccumulatedStressEngine(com.agri.stress.infrastructure.config.StressToleranceProperties properties) {
        this.maxJumpRatio = properties.getDirtyMaxJumpRatio();
        this.minValidSamples = properties.getDirtyMinValidSamples();
    }

    public StressOutcome evaluate(List<MetricSample> samples, ResolvedTolerance tolerance,
                                  DeviceSnapshot devices, boolean greenhouse) {
        StressOutcome outcome = new StressOutcome();
        if (samples == null || samples.isEmpty()) {
            outcome.setSummary("窗口内没有可用传感数据，已回退传统阈值告警模式");
            outcome.setDataQuality("NO_DATA");
            return outcome;
        }

        Map<String, List<MetricSample>> grouped = new LinkedHashMap<>();
        for (MetricSample s : samples) {
            grouped.computeIfAbsent(s.getMetricCode(), k -> new ArrayList<>()).add(s);
        }

        int dropped = 0;
        int used = 0;
        Long minId = null;
        Long maxId = null;
        List<StressEventResult> events = new ArrayList<>();

        for (String code : grouped.keySet()) {
            List<MetricSample> series = grouped.get(code);
            series.sort(Comparator.comparing(MetricSample::getCollectTime));
            List<MetricSample> clean = sanitize(series);
            dropped += series.size() - clean.size();
            used += clean.size();
            for (MetricSample s : clean) {
                if (minId == null || s.getMetricId() < minId) {
                    minId = s.getMetricId();
                }
                if (maxId == null || s.getMetricId() > maxId) {
                    maxId = s.getMetricId();
                }
            }
            grouped.put(code, clean);
        }

        for (StressType type : StressType.values()) {
            List<MetricSample> series = grouped.get(type.getMetricCode());
            if (series == null || series.size() < Math.max(2, minValidSamples)) {
                continue;
            }
            StressEventResult event = evaluateType(type, series, tolerance);
            if (event != null) {
                event.setRootCause(resolveRootCause(type, event, devices, greenhouse).name());
                events.add(event);
            }
        }

        outcome.setMetricIdStart(minId);
        outcome.setMetricIdEnd(maxId);
        outcome.setSampleCount(used);
        outcome.setDroppedSamples(dropped);
        outcome.setDataQuality(dropped > 0 ? "DRIFT_FILTERED" : "OK");
        outcome.setEvents(events);

        if (events.isEmpty()) {
            outcome.setStressLevel("NONE");
            outcome.setSummary("窗口内各指标均处于耐受区间，未形成累积胁迫。");
            return outcome;
        }

        int totalMinutes = 0;
        double index = 0;
        StressLevel worst = StressLevel.NONE;
        StressEventResult dominant = null;
        double dominantScore = -1;
        boolean instant = false;
        RootCause cause = RootCause.UNKNOWN;
        for (StressEventResult e : events) {
            totalMinutes = Math.max(totalMinutes, e.getAccumulatedMinutes());
            index += e.getAccumulatedMinutes() * (1 + e.getExceedRatio().doubleValue());
            StressLevel level = StressLevel.of(e.getStressLevel());
            worst = StressLevel.max(worst, level);
            double score = level.getSeverity() * 1000.0 + e.getAccumulatedMinutes();
            if (score > dominantScore) {
                dominantScore = score;
                dominant = e;
            }
            instant = instant || (e.getExceedRatio() != null && e.getExceedRatio().doubleValue() >= 1.0);
            cause = mergeCause(cause, RootCause.of(e.getRootCause()));
        }

        outcome.setStressLevel(worst.name());
        outcome.setAccumulatedMinutes(totalMinutes);
        outcome.setAccumulateIndex(BigDecimal.valueOf(index).setScale(2, RoundingMode.HALF_UP));
        outcome.setInstantExceeded(instant);
        outcome.setRootCause(cause.name());
        if (dominant != null) {
            outcome.setDominantType(dominant.getStressType());
            StressType type = StressType.of(dominant.getStressType());
            outcome.setSummary(String.format("%s%s，累积胁迫 %d 分钟（%s级），根因：%s。",
                    type == null ? "环境胁迫" : type.getLabel(),
                    instant ? "并存在瞬时超限" : "以持续累积伤害为主",
                    totalMinutes, worst.getLabel(), cause.getLabel()));
        }
        return outcome;
    }

    /* ---------------- 脏数据甄别 ---------------- */

    private List<MetricSample> sanitize(List<MetricSample> series) {
        List<MetricSample> clean = new ArrayList<>();
        double[] range = VALID_RANGE.get(series.get(0).getMetricCode());
        double span = range == null ? 1 : Math.max(1, range[1] - range[0]);
        Double prev = null;
        for (MetricSample s : series) {
            if (s.getValue() == null) {
                continue;
            }
            double v = s.getValue().doubleValue();
            if (range != null && (v < range[0] || v > range[1])) {
                continue;
            }
            if (prev != null && Math.abs(v - prev) / span > maxJumpRatio) {
                // 单点跳变视为传感器漂移，直接剔除并保留上一个可信值
                continue;
            }
            clean.add(s);
            prev = v;
        }
        return clean;
    }

    /* ---------------- 单类胁迫计算 ---------------- */

    private StressEventResult evaluateType(StressType type, List<MetricSample> series, ResolvedTolerance tolerance) {
        double threshold = tolerance.threshold(type.name());
        boolean upper = type.isUpperBound();
        double span = Math.max(1, Math.abs(threshold) * 0.2);

        int minutes = 0;
        double index = 0;
        double peak = 0;
        double maxRatio = 0;
        LocalDateTime started = null;
        LocalDateTime ended = null;
        double lastValue = 0;

        for (int i = 0; i < series.size(); i++) {
            MetricSample cur = series.get(i);
            double v = cur.getValue().doubleValue();
            int dt = 30;
            if (i > 0) {
                long diff = Duration.between(series.get(i - 1).getCollectTime(), cur.getCollectTime()).toMinutes();
                dt = (int) Math.max(1, Math.min(60, diff));
            }
            double ratio = upper ? (v - threshold) / span : (threshold - v) / span;
            if (ratio <= 0) {
                continue;
            }
            ratio = Math.min(ratio, 3);
            minutes += dt;
            index += dt * (1 + ratio);
            if (ratio > maxRatio) {
                maxRatio = ratio;
                peak = v;
            }
            lastValue = v;
            if (started == null) {
                started = cur.getCollectTime();
            }
            ended = cur.getCollectTime();
        }

        if (minutes <= 0) {
            return null;
        }
        StressLevel level = levelOf(minutes, tolerance.warnMinutes(type.name()), tolerance.severeMinutes(type.name()));
        if (level == StressLevel.NONE) {
            return null;
        }
        StressEventResult event = new StressEventResult();
        event.setStressType(type.name());
        event.setStressLevel(level.name());
        event.setAccumulatedMinutes(minutes);
        event.setPeakValue(BigDecimal.valueOf(peak == 0 ? lastValue : peak).setScale(2, RoundingMode.HALF_UP));
        event.setThresholdValue(BigDecimal.valueOf(threshold).setScale(2, RoundingMode.HALF_UP));
        event.setExceedRatio(BigDecimal.valueOf(maxRatio).setScale(3, RoundingMode.HALF_UP));
        event.setStartedAt(started);
        event.setEndedAt(ended);
        return event;
    }

    private StressLevel levelOf(int minutes, int warn, int severe) {
        if (minutes <= 0) {
            return StressLevel.NONE;
        }
        if (minutes >= severe) {
            return StressLevel.HIGH;
        }
        if (minutes >= warn) {
            return StressLevel.MEDIUM;
        }
        return StressLevel.LOW;
    }

    /* ---------------- 根因溯源 ---------------- */

    private RootCause resolveRootCause(StressType type, StressEventResult event, DeviceSnapshot devices,
                                       boolean greenhouse) {
        boolean severeEnough = StressLevel.of(event.getStressLevel()).getSeverity() >= 2
                || event.getAccumulatedMinutes() >= 60;
        boolean natural = false;
        boolean device = false;
        switch (type) {
            case HEAT:
                natural = true;
                device = devices.isFanPresent() && !devices.isFanOnline();
                break;
            case HIGH_LIGHT:
                natural = true;
                device = devices.isShadePresent() && !devices.isShadeOnline();
                break;
            case DROUGHT:
                device = !devices.isIrrigationPresent() || !devices.isIrrigationOnline();
                natural = !greenhouse;
                break;
            case LOW_LIGHT:
                natural = !greenhouse;
                device = greenhouse && !devices.isShadeOnline() && !devices.hasAnyActuator();
                break;
            case HUMID_STUFFY:
                device = (devices.isFanPresent() && !devices.isFanOnline())
                        || (devices.isShadePresent() && !devices.isShadeOnline())
                        || !devices.isFanPresent();
                natural = !greenhouse;
                break;
            default:
                break;
        }
        natural = natural && severeEnough;
        device = device && severeEnough;
        if (natural && device) {
            return RootCause.MIXED;
        }
        if (device) {
            return RootCause.DEVICE_INACTIVE;
        }
        if (natural) {
            return RootCause.NATURAL_WEATHER;
        }
        return RootCause.UNKNOWN;
    }

    private RootCause mergeCause(RootCause current, RootCause next) {
        if (current == next) {
            return current;
        }
        if (current == RootCause.UNKNOWN) {
            return next;
        }
        if (next == RootCause.UNKNOWN) {
            return current;
        }
        return RootCause.MIXED;
    }
}
