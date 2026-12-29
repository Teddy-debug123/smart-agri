package com.agri.forecast.interfaces.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 沙盒推演请求：用户自定义地区 / 时间段 / 数值序列，直接跑趋势推演模型，不落库、不依赖真实设备
 */
@Data
@Schema(description = "沙盒推演请求（不落库，结果仅供演示）")
public class SimulateRequest {

    @Schema(description = "推演起点 yyyy-MM-dd HH:mm:ss，缺省取样本中的最大采集时间")
    private String anchor;

    @Schema(description = "推演时长（小时）：6/12/24，非法值按 24", example = "24")
    private Integer horizonHours = 24;

    @Schema(description = "是否温室场景，缺省 true", example = "true")
    private Boolean greenhouse = true;

    @Schema(description = "地区信息，仅用于回显")
    private Region region;

    @Schema(description = "作物信息，仅用于回显")
    private Crop crop;

    @Schema(description = "历史样本序列，至少 6 条")
    private List<Sample> samples;

    @Schema(description = "外部气象修正（指标编码 -> 数值），为空时模型降级为本地趋势外推")
    private Map<String, Double> weather;

    @Data
    @Schema(description = "地区信息（仅回显）")
    public static class Region {
        private String name;
        private Double lat;
        private Double lon;
    }

    @Data
    @Schema(description = "作物信息（仅回显）")
    public static class Crop {
        private String name;
        private String stage;
    }

    @Data
    @Schema(description = "自定义样本点")
    public static class Sample {
        @Schema(description = "采集时间 yyyy-MM-dd HH:mm:ss")
        private String time;

        @Schema(description = "指标编码：TEMP / HUMIDITY / SOIL_MOISTURE / LIGHT")
        private String metricCode;

        @Schema(description = "数值")
        private BigDecimal value;
    }
}
