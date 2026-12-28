package com.agri.contracts.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 适宜性评估结果事件负载（同时用于回写 agri-resource 关联绑定）
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class SuitabilityEvaluatedPayload {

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
}
