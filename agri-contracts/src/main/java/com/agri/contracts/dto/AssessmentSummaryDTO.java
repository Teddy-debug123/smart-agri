package com.agri.contracts.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 适宜性评估统计概览
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class AssessmentSummaryDTO {

    private Long totalAssessments;
    private Long coveredParcels;
    private BigDecimal avgScore;
    private Map<String, Long> gradeDistribution;
    private Map<String, Long> riskDistribution;
}
