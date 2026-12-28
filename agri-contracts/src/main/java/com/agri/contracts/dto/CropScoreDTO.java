package com.agri.contracts.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 作物适宜性排名项
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class CropScoreDTO {

    private String cropCode;
    private String cropName;
    private BigDecimal totalScore;
    private String grade;
    private Boolean recommended;
}
