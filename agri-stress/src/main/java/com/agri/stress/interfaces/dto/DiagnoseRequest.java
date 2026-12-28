package com.agri.stress.interfaces.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;

/**
 * 胁迫诊断请求：支持实时（REALTIME）与自定义区间回溯（RETRO）
 */
@Data
@Schema(description = "胁迫诊断请求")
public class DiagnoseRequest {

    @NotNull
    @Schema(description = "地块ID（与传感时序 parcelId 对齐）", example = "1")
    private Long parcelId;

    @Schema(description = "作物名称，缺省时自动从 agri-farm 读取")
    private String cropName;

    @Schema(description = "生育期，缺省时按种植批次自动推断")
    private String growthStage;

    @Schema(description = "诊断模式：REALTIME / RETRO", example = "REALTIME")
    private String mode = "REALTIME";

    @Schema(description = "回溯开始时间 yyyy-MM-dd HH:mm:ss，RETRO 模式必填")
    private String windowStart;

    @Schema(description = "回溯结束时间 yyyy-MM-dd HH:mm:ss，RETRO 模式必填")
    private String windowEnd;

    @Schema(description = "是否强制重算（忽略同窗口去重）", example = "false")
    private Boolean force = false;
}
