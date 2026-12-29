package com.agri.forecast.application;

import com.agri.contracts.common.ErrorCode;
import com.agri.contracts.exception.ApiException;
import com.agri.forecast.domain.service.ForecastOutcome;
import com.agri.forecast.domain.service.ForecastPoint;
import com.agri.forecast.domain.service.SamplePoint;
import com.agri.forecast.domain.service.TrendForecastEngine;
import com.agri.forecast.interfaces.dto.SimulateRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 沙盒推演服务：把用户自定义的数值序列直接喂给趋势推演模型，全程只读计算，不落库、不依赖真实设备
 */
@Slf4j
@Service
public class ForecastSimulateService {

    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    /** 沙盒允许的指标编码，其余编码视为脏数据丢弃 */
    private static final Set<String> METRICS = new HashSet<>(
            Arrays.asList("TEMP", "HUMIDITY", "SOIL_MOISTURE", "LIGHT"));
    /** 沙盒推演最少有效样本数 */
    private static final int MIN_SAMPLES = 6;

    private final TrendForecastEngine engine;

    public ForecastSimulateService(TrendForecastEngine engine) {
        this.engine = engine;
    }

    /**
     * 执行一次沙盒推演，返回可直接序列化的结果结构
     */
    public Map<String, Object> simulate(SimulateRequest req) {
        List<SamplePoint> history = new ArrayList<>();
        LocalDateTime latest = null;
        for (SimulateRequest.Sample s : nullToEmpty(req.getSamples())) {
            if (s == null || s.getMetricCode() == null || s.getValue() == null) {
                continue;
            }
            String code = s.getMetricCode().trim().toUpperCase();
            if (!METRICS.contains(code)) {
                continue;
            }
            LocalDateTime time = parseTime(s.getTime());
            history.add(new SamplePoint(code, time, s.getValue()));
            if (latest == null || time.isAfter(latest)) {
                latest = time;
            }
        }
        if (history.size() < MIN_SAMPLES) {
            throw new ApiException(ErrorCode.BAD_REQUEST,
                    "样本不足：沙盒推演至少需要 " + MIN_SAMPLES + " 条有效样本（当前 " + history.size() + " 条）");
        }

        LocalDateTime anchor = parseTime(req.getAnchor() == null || req.getAnchor().trim().isEmpty()
                ? null : req.getAnchor());
        if (anchor == null) {
            anchor = latest == null ? LocalDateTime.now() : latest;
        }
        int horizon = horizonOf(req.getHorizonHours());
        boolean greenhouse = req.getGreenhouse() == null || req.getGreenhouse();
        Map<String, Double> weather = req.getWeather() == null
                ? Collections.<String, Double>emptyMap() : req.getWeather();

        ForecastOutcome outcome = engine.forecast(history, anchor, horizon, weather, greenhouse);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("simulated", true);
        data.put("anchor", anchor.format(TS));
        data.put("horizonHours", horizon);
        data.put("degrade", outcome.isDegrade());
        data.put("confidenceLevel", outcome.getConfidenceLevel());

        Map<String, Object> channels = new LinkedHashMap<>();
        for (Map.Entry<String, List<ForecastPoint>> entry : outcome.getChannels().entrySet()) {
            List<Map<String, Object>> points = new ArrayList<>();
            for (ForecastPoint p : entry.getValue()) {
                Map<String, Object> point = new LinkedHashMap<>();
                point.put("time", p.getTime().format(TS));
                point.put("value", p.getValue());
                points.add(point);
            }
            channels.put(entry.getKey(), points);
        }
        data.put("channels", channels);

        Map<String, Object> summary = new LinkedHashMap<>(outcome.getSummary());
        summary.put("region", req.getRegion() == null ? null : req.getRegion().getName());
        summary.put("crop", req.getCrop() == null ? null : req.getCrop().getName());
        summary.put("growthStage", req.getCrop() == null ? null : req.getCrop().getStage());
        summary.put("greenhouse", greenhouse);
        summary.put("sampleCount", history.size());
        data.put("summary", summary);
        return data;
    }

    /** 只允许 6/12/24 小时，非法值按 24 处理 */
    private int horizonOf(Integer value) {
        if (value == null) {
            return 24;
        }
        int h = value;
        return h == 6 || h == 12 || h == 24 ? h : 24;
    }

    /** 时间解析：兼容 yyyy-MM-dd HH:mm:ss / yyyy-MM-ddTHH:mm:ss / yyyy-MM-dd HH:mm */
    private LocalDateTime parseTime(String text) {
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        String v = text.trim().replace(' ', 'T');
        if (v.length() == 16) {
            v = v + ":00";
        }
        try {
            return LocalDateTime.parse(v);
        } catch (Exception e) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "时间格式错误，应为 yyyy-MM-dd HH:mm:ss：" + text);
        }
    }

    private List<SimulateRequest.Sample> nullToEmpty(List<SimulateRequest.Sample> list) {
        return list == null ? Collections.<SimulateRequest.Sample>emptyList() : list;
    }
}
