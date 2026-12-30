package com.agri.contracts.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.math.BigDecimal;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class DimensionScoreDTO {

    private String dimension;
    private String label;
    private BigDecimal indicatorValue;
    private String unit;
    private BigDecimal score;
    private BigDecimal weight;
    private BigDecimal weightedScore;

    private String status;
    private String suggestion;
}
