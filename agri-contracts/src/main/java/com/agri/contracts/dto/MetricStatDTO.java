package com.agri.contracts.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.math.BigDecimal;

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
