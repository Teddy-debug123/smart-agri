package com.agri.stress.domain.service;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@AllArgsConstructor
public class MetricSample {

    private Long metricId;
    private String metricCode;
    private LocalDateTime collectTime;
    private BigDecimal value;
}
