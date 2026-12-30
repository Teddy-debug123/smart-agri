package com.agri.stress.domain.service;

import lombok.Data;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Data
public class StressOutcome {

    private String stressLevel = "NONE";
    private String dominantType;
    private int accumulatedMinutes;
    private BigDecimal accumulateIndex = BigDecimal.ZERO;
    private boolean instantExceeded;
    private String rootCause = "UNKNOWN";
    private String dataQuality = "OK";
    private String summary;
    private Long metricIdStart;
    private Long metricIdEnd;
    private int sampleCount;
    private int droppedSamples;
    private List<StressEventResult> events = new ArrayList<>();
}
