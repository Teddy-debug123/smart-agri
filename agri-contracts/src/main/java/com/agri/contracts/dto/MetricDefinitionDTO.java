package com.agri.contracts.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.math.BigDecimal;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class MetricDefinitionDTO {

    private Long id;
    private String metricCode;
    private String metricName;
    private String unit;
    private String category;
    private BigDecimal validMin;
    private BigDecimal validMax;
    private BigDecimal optimalMin;
    private BigDecimal optimalMax;
    private String description;
    private Integer enabled;
}
