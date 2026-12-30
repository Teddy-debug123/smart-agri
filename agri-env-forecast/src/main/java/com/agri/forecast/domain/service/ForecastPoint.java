package com.agri.forecast.domain.service;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class ForecastPoint {

    private String metricCode;
    private LocalDateTime time;
    private BigDecimal value;
    private BigDecimal lowerBound;
    private BigDecimal upperBound;
    private String confidence;
    private String source;
}
