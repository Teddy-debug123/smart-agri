package com.agri.stress.interfaces.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 诊断结果视图：结论 + 单类事件 + 处方
 */
@Data
@Schema(description = "胁迫诊断结果")
public class DiagnosisVO {

    private Long id;
    private String diagnosisNo;
    private Long parcelId;
    private String cropName;
    private String growthStage;
    private String mode;
    private LocalDateTime windowStart;
    private LocalDateTime windowEnd;
    private String stressLevel;
    private String stressLevelLabel;
    private String dominantType;
    private String dominantTypeLabel;
    private Integer accumulatedMinutes;
    private BigDecimal accumulateIndex;
    private Boolean instantExceeded;
    private String rootCause;
    private String rootCauseLabel;
    private String dataQuality;
    private String summary;
    private LocalDateTime createdAt;
    private List<EventVO> events;
    private List<PrescriptionVO> prescriptions;

    @Data
    @Schema(description = "单类胁迫事件")
    public static class EventVO {
        private String stressType;
        private String stressTypeLabel;
        private String stressLevel;
        private Integer accumulatedMinutes;
        private BigDecimal peakValue;
        private BigDecimal thresholdValue;
        private BigDecimal exceedRatio;
        private String rootCause;
        private LocalDateTime startedAt;
        private LocalDateTime endedAt;
    }

    @Data
    @Schema(description = "分级农事处方")
    public static class PrescriptionVO {
        private Long id;
        private String stressType;
        private String stressTypeLabel;
        private String stressLevel;
        private String title;
        private List<String> actions;
        private String urgency;
        private String status;
        private LocalDateTime dispatchedAt;
    }
}
