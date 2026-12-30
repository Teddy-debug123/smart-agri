package com.agri.contracts.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.math.BigDecimal;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class RiskWarningDTO {

    private String riskCode;

    private String riskType;

    private String level;
    private String metricCode;
    private String metricName;
    private BigDecimal currentValue;
    private String thresholdDesc;
    private String message;
    private String suggestion;
}
