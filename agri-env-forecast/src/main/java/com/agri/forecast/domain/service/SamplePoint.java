package com.agri.forecast.domain.service;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 历史样本点
 */
@Data
@AllArgsConstructor
public class SamplePoint {

    private String metricCode;
    private LocalDateTime time;
    private BigDecimal value;
}
