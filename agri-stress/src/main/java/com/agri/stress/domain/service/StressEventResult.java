package com.agri.stress.domain.service;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 单类胁迫的计算结果
 */
@Data
public class StressEventResult {

    private String stressType;
    private String stressLevel;
    private int accumulatedMinutes;
    private BigDecimal peakValue;
    private BigDecimal thresholdValue;
    private BigDecimal exceedRatio;
    private String rootCause;
    private LocalDateTime startedAt;
    private LocalDateTime endedAt;
}
