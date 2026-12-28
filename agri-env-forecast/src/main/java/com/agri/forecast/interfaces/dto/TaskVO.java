package com.agri.forecast.interfaces.dto;

import com.agri.forecast.domain.service.ForecastPoint;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 推演任务视图：任务状态 + 逐点曲线 + 预胁迫窗口 + 三套预案
 */
@Data
@Schema(description = "推演任务结果")
public class TaskVO {

    private Long id;
    private String taskNo;
    private Long parcelId;
    private Integer horizonHours;
    private String scenario;
    private String status;
    private Integer progress;
    private String confidenceLevel;
    private Integer degradeMode;
    private LocalDateTime anchor;
    private LocalDateTime queuedAt;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private String errorMsg;
    private Map<String, Object> summary;
    private List<Channel> channels;
    private List<PrecheckVO> prechecks;
    private List<PlanVO> plans;

    @Data
    @Schema(description = "指标推演通道")
    public static class Channel {
        private String metricCode;
        private String metricName;
        private String unit;
        private List<ForecastPoint> points;
    }

    @Data
    @Schema(description = "预胁迫窗口")
    public static class PrecheckVO {
        private String stressType;
        private String stressTypeLabel;
        private String stressLevel;
        private Double probability;
        private LocalDateTime start;
        private LocalDateTime end;
        private Integer minutes;
        private String rootCause;
    }

    @Data
    @Schema(description = "调控预案")
    public static class PlanVO {
        private Long id;
        private String planType;
        private String planTypeLabel;
        private String title;
        private String riskLevel;
        private List<Map<String, Object>> actions;
        private String expectedEffect;
        private String status;
        private LocalDateTime appliedAt;
    }
}
