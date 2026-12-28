package com.agri.forecast.domain.service;

import com.agri.forecast.infrastructure.config.ForecastProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 温室环境趋势推演模型：
 * 历史均值基线 + 日变化正弦/日照曲线 + 一阶趋势外推 + 外部气象修正；
 * 输出 6/12/24h 逐点曲线、置信区间与置信度标签；气象源中断时降级为纯本地趋势外推。
 */
@Slf4j
@Service
public class TrendForecastEngine {

    private static final double[] TEMP_RANGE = {-20, 55};
    private static final double[] HUMI_RANGE = {5, 100};
    private static final double[] SOIL_RANGE = {0, 100};
    private static final double[] LIGHT_RANGE = {0, 200000};

    private final ForecastProperties properties;

    public TrendForecastEngine(ForecastProperties properties) {
        this.properties = properties;
    }

    /**
     * @param history  历史样本（按指标分组前）
     * @param anchor   推演起点（最新采集时刻）
     * @param weather  外部气象修正（可为空 Map，表示降级）
     */
    public ForecastOutcome forecast(List<SamplePoint> history, LocalDateTime anchor, int horizonHours,
                                   Map<String, Double> weather, boolean greenhouse) {
        ForecastOutcome outcome = new ForecastOutcome();
        outcome.setAnchor(anchor);
        outcome.setHorizonHours(horizonHours);
        outcome.setDegrade(weather == null || weather.isEmpty());
        outcome.setConfidenceLevel(confidenceLevel(horizonHours));

        Map<String, List<SamplePoint>> grouped = new LinkedHashMap<>();
        if (history != null) {
            for (SamplePoint p : history) {
                if (p.getMetricCode() != null && p.getValue() != null && p.getTime() != null) {
                    grouped.computeIfAbsent(p.getMetricCode(), k -> new ArrayList<>()).add(p);
                }
            }
        }

        int step = Math.max(15, properties.getStepMinutes());
        int steps = (int) Math.ceil(horizonHours * 60.0 / step);
        for (Map.Entry<String, List<SamplePoint>> entry : grouped.entrySet()) {
            String code = entry.getKey();
            List<SamplePoint> series = entry.getValue();
            series.sort((a, b) -> a.getTime().compareTo(b.getTime()));
            outcome.getChannels().put(code, project(code, series, anchor, step, steps, weather, greenhouse));
        }
        outcome.getSummary().put("channelCount", outcome.getChannels().size());
        outcome.getSummary().put("pointCount", outcome.allPoints().size());
        outcome.getSummary().put("degrade", outcome.isDegrade());
        return outcome;
    }

    private List<ForecastPoint> project(String code, List<SamplePoint> series, LocalDateTime anchor, int step,
                                        int steps, Map<String, Double> weather, boolean greenhouse) {
        double amp = amplitude(code);
        if (greenhouse) {
            amp *= 0.65;
        }
        int tail = Math.min(6, series.size());
        double baseline = 0;
        for (int i = series.size() - tail; i < series.size(); i++) {
            baseline += series.get(i).getValue().doubleValue();
        }
        baseline /= Math.max(1, tail);
        double last = series.get(series.size() - 1).getValue().doubleValue();
        double slope = series.size() >= 2
                ? (last - series.get(Math.max(0, series.size() - tail)).getValue().doubleValue()) / Math.max(1, tail)
                : 0;
        slope = Math.max(-amp * 0.15, Math.min(amp * 0.15, slope * 0.5));

        double[] range = range(code);
        List<ForecastPoint> points = new ArrayList<>();
        for (int i = 1; i <= steps; i++) {
            LocalDateTime t = anchor.plusMinutes((long) step * i);
            double hours = i * step / 60.0;
            double value = baseline + diurnal(code, t, amp) + slope * hours;

            if (weather != null && !weather.isEmpty()) {
                Double ext = weather.get(code);
                if (ext != null) {
                    value = value * 0.6 + ext * 0.4;
                }
            }
            value = clamp(value, range[0], range[1]);
            double half = Math.max(amp * 0.2, amp * (0.25 + 0.05 * hours));
            if ("LIGHT".equals(code)) {
                half = Math.max(400, value * (0.08 + 0.04 * hours));
            }
            ForecastPoint p = new ForecastPoint();
            p.setMetricCode(code);
            p.setTime(t);
            p.setValue(round(value));
            p.setLowerBound(round(clamp(value - half, range[0], range[1])));
            p.setUpperBound(round(clamp(value + half, range[0], range[1])));
            p.setConfidence(confidenceLevel((int) Math.ceil(hours)));
            p.setSource(weather != null && weather.containsKey(code) ? "WEATHER_API" : "LOCAL_TREND");
            points.add(p);
        }
        return points;
    }

    /**
     * 日变化曲线：温度峰值 14:00、湿度反向、光照日照正弦、土壤水分缓慢下降
     */
    private double diurnal(String code, LocalDateTime t, double amp) {
        int hour = t.getHour();
        switch (code) {
            case "TEMP":
                return amp * Math.sin(2 * Math.PI * (hour - 8) / 24.0);
            case "HUMIDITY":
                return -amp * Math.sin(2 * Math.PI * (hour - 8) / 24.0);
            case "LIGHT": {
                if (hour < 6 || hour > 18) {
                    return 0;
                }
                return Math.max(0, 1.2 * amp * Math.sin(Math.PI * (hour - 6) / 12.0));
            }
            case "SOIL_MOISTURE": {
                double decay = -0.12 * (t.getHour() % 24 == 0 ? 1 : 0.6);
                return hour == 6 ? decay + 1.5 : decay;
            }
            default:
                return 0;
        }
    }

    private double amplitude(String code) {
        switch (code) {
            case "TEMP":
                return 3.2;
            case "HUMIDITY":
                return 7.5;
            case "LIGHT":
                return 45000;
            case "SOIL_MOISTURE":
                return 2.2;
            default:
                return 1;
        }
    }

    private double[] range(String code) {
        if ("TEMP".equals(code)) {
            return TEMP_RANGE;
        }
        if ("HUMIDITY".equals(code)) {
            return HUMI_RANGE;
        }
        if ("SOIL_MOISTURE".equals(code)) {
            return SOIL_RANGE;
        }
        return LIGHT_RANGE;
    }

    private String confidenceLevel(int hours) {
        if (hours <= properties.getConfidence().getHighHours()) {
            return "HIGH";
        }
        if (hours <= properties.getConfidence().getMediumHours()) {
            return "MEDIUM";
        }
        return "REFERENCE";
    }

    private double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }

    private BigDecimal round(double v) {
        return BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP);
    }

    public Map<String, Double> emptyWeather() {
        return Collections.emptyMap();
    }
}
