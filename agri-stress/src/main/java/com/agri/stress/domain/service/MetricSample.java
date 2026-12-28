package com.agri.stress.domain.service;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 参与胁迫计算的单点时序样本
 */
@Data
@AllArgsConstructor
public class MetricSample {

    private Long metricId;
    private String metricCode;
    private LocalDateTime collectTime;
    private BigDecimal value;
}
