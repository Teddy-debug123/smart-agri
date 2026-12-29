package com.agri.meteo.interfaces.dto;

import com.agri.meteo.domain.model.MeteoSpot;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 推演边界修正结果：修正后的概率、修正因子、气象依据与三套预案的气象联动备注
 */
@Data
@Schema(description = "推演边界修正结果")
public class BoundaryAdjustVO {

    private MeteoSpot region;
    @Schema(description = "是否已结合区域气象修正")
    private boolean weatherAdjusted;
    @Schema(description = "气象源是否不可用（true 时前端展示降级提示）")
    private boolean degrade;
    private String note;
    private Summary summary;
    private List<Window> windows;
    private List<PlanNote> planNotes;

    @Data
    @Schema(description = "窗口内区域气象统计")
    public static class Summary {
        private double maxTemp;
        private double minTemp;
        private double meanCloud;
        private double sumPrecip;
        private double maxWind;
        private double meanHumidity;
        private int rainHours;
        private String confidence;
        private String confidenceLabel;
    }

    @Data
    @Schema(description = "修正后的预胁迫窗口")
    public static class Window {
        private String stressType;
        private String stressLevel;
        private String start;
        private String end;
        /** 室内推演原始概率 */
        private double baseProbability;
        /** 结合区域气象后的概率 */
        private double probability;
        /** 修正因子，>1 表示气象抬高风险 */
        private double adjustFactor;
        private String reason;
    }

    @Data
    @Schema(description = "预案气象联动备注")
    public static class PlanNote {
        private String planType;
        private String planTypeLabel;
        private String note;
        private String trigger;
    }
}