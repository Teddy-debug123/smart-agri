package com.agri.contracts.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 单维度适宜性得分
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class DimensionScoreDTO {

    /** 维度编码：TEMP/HUMIDITY/SOIL_MOISTURE/LIGHT/SOIL_PH/CO2/ORGANIC_MATTER */
    private String dimension;
    private String label;
    private BigDecimal indicatorValue;
    private String unit;
    private BigDecimal score;
    private BigDecimal weight;
    private BigDecimal weightedScore;
    /** OPTIMAL/SUBOPTIMAL/OUT_OF_RANGE/NO_DATA */
    private String status;
    private String suggestion;
}
