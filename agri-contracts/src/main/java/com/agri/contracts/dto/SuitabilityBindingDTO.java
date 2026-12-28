package com.agri.contracts.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 适宜性评估结果回写绑定 DTO（agri-suitability → agri-resource）
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class SuitabilityBindingDTO {

    private Long parcelId;
    private Long assessmentId;
    private String assessmentNo;
    private String cropName;
    private BigDecimal totalScore;
    private String grade;
    private String riskLevel;
    private Integer riskCount;
    private String recommendedCrop;
    private String zoneType;
    private LocalDateTime evaluatedAt;
    private Integer assessmentVersion;
    private String source;
}
