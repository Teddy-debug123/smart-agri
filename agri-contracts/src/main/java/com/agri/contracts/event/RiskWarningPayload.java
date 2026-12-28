package com.agri.contracts.event;

import com.agri.contracts.dto.RiskWarningDTO;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 适宜性风险预警事件负载
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class RiskWarningPayload {

    private Long parcelId;
    private Long assessmentId;
    private String assessmentNo;
    private String cropName;
    private String overallRiskLevel;
    private Integer riskCount;
    private List<RiskWarningDTO> risks;
    private LocalDateTime evaluatedAt;
}
