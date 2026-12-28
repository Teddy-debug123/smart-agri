package com.agri.contracts.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 适宜性评估聚合结果 DTO
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class AssessmentDTO {

    private Long id;
    private String assessmentNo;
    private Long parcelId;
    private Long farmId;
    private String parcelName;
    private String currentCrop;
    private String primaryCrop;
    private BigDecimal totalScore;
    private String grade;
    private String riskLevel;
    private Integer riskCount;
    private String recommendedCrop;
    private String zoneType;
    private List<DimensionScoreDTO> dimensions;
    private List<CropScoreDTO> ranking;
    private List<RiskWarningDTO> risks;
    private String advice;
    private String resourceDataVersion;
    private Long snapshotId;
    private String triggerType;
    private String traceId;
    private LocalDateTime createTime;
    private Integer assessmentVersion;
}
