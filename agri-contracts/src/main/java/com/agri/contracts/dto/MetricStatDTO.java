package com.agri.contracts.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 某地块单指标统计（均值/极值/最新值）
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class MetricStatDTO {

    private String metricCode;
    private String metricName;
    private String unit;
    private BigDecimal avgValue;
    private BigDecimal maxValue;
    private BigDecimal minValue;
    private BigDecimal latestValue;
    private Long sampleCount;
}
