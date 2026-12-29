package com.agri.meteo.interfaces.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 推演边界修正请求：把温室推演得到的预胁迫窗口送上区域气象边界，回算修正后的风险概率与预案联动备注
 */
@Data
@Schema(description = "推演边界修正请求")
public class BoundaryAdjustRequest {

    private Double lat;
    private Double lon;
    @Schema(description = "区域编码，形如 CN-370200，可与经纬度二选一")
    private String regionCode;
    @Schema(description = "区县名，可选")
    private String district;
    private String cropName;
    private String growthStage;

    @Schema(description = "预胁迫窗口列表，概率为室内推演原始值")
    private List<Window> windows;

    @Data
    @Schema(description = "预胁迫窗口")
    public static class Window {
        @Schema(description = "胁迫类型：HEAT/DROUGHT/HIGH_LIGHT/LOW_LIGHT/HUMID_STUFFY")
        private String stressType;
        @Schema(description = "胁迫等级：NONE/LOW/MEDIUM/HIGH")
        private String stressLevel;
        private String start;
        private String end;
        @Schema(description = "室内推演给出的原始概率 0-1")
        private Double probability;
    }
}