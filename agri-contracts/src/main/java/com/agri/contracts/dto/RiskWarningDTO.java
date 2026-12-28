package com.agri.contracts.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 适宜性风险预警项
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class RiskWarningDTO {

    private String riskCode;
    /** TEMPERATURE/HUMIDITY/SOIL_MOISTURE/LIGHT/SOIL_PH/CO2/NUTRIENT/DATA */
    private String riskType;
    /** LOW/MEDIUM/HIGH/CRITICAL */
    private String level;
    private String metricCode;
    private String metricName;
    private BigDecimal currentValue;
    private String thresholdDesc;
    private String message;
    private String suggestion;
}
