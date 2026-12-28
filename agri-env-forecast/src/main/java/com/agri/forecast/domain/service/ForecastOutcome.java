package com.agri.forecast.domain.service;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 推演整体结果
 */
@Data
public class ForecastOutcome {

    private LocalDateTime anchor;
    private int horizonHours;
    private String confidenceLevel = "REFERENCE";
    private boolean degrade;
    private Map<String, List<ForecastPoint>> channels = new LinkedHashMap<>();
    private Map<String, Object> summary = new LinkedHashMap<>();

    public List<ForecastPoint> allPoints() {
        List<ForecastPoint> list = new ArrayList<>();
        channels.values().forEach(list::addAll);
        return list;
    }
}
