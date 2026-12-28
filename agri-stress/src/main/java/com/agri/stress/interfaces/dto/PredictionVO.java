package com.agri.stress.interfaces.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 预胁迫推演结果（与 agri-env-forecast 输出格式对齐）
 */
@Data
@Schema(description = "预胁迫推演结果")
public class PredictionVO {

    private Long parcelId;
    private String cropName;
    private String growthStage;
    private String stressLevel;
    private String dominantType;
    private Integer accumulatedMinutes;
    private BigDecimal accumulateIndex;
    private String rootCause;
    private String summary;
    private String dataQuality;
    private List<Window> windows;

    @Data
    public static class Window {
        private String stressType;
        private String stressTypeLabel;
        private String stressLevel;
        private LocalDateTime start;
        private LocalDateTime end;
        private Integer minutes;
        private BigDecimal probability;
        private BigDecimal peakValue;
        private BigDecimal thresholdValue;
    }
}
