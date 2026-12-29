package com.agri.stress.interfaces.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 沙盒诊断请求：用户自定义作物/生育期/数值序列，直接跑累积胁迫模型，不落库、不依赖真实设备
 */
@Data
@Schema(description = "沙盒胁迫诊断请求（不落库，结果仅供演示）")
public class AdhocDiagnoseRequest {

    @Schema(description = "是否温室场景，缺省 true", example = "true")
    private Boolean greenhouse = true;

    @Schema(description = "作物名称，用于解析耐受参数", example = "番茄")
    private String cropName;

    @Schema(description = "生育期，用于解析耐受参数", example = "结果期")
    private String growthStage;

    @Schema(description = "自定义样本序列（建议每 30 分钟一点）")
    private List<Sample> samples;

    @Schema(description = "阈值覆盖（可选），优先级高于耐受参数目录")
    private Tolerance tolerance;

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

    @Data
    @Schema(description = "阈值覆盖项，为空表示沿用耐受参数目录解析结果")
    public static class Tolerance {
        @Schema(description = "高温阈值（TEMP 上限）")
        private Double tempHigh;

        @Schema(description = "低温阈值（当前五类胁迫模型未建模，仅保留字段兼容）")
        private Double tempLow;

        @Schema(description = "高湿闷棚阈值（HUMIDITY 上限）")
        private Double humidityHigh;

        @Schema(description = "干旱阈值（SOIL_MOISTURE 下限）")
        private Double soilLow;

        @Schema(description = "强光阈值（LIGHT 上限）")
        private Double lightHigh;

        @Schema(description = "弱光阈值（LIGHT 下限）")
        private Double lightLow;
    }
}
