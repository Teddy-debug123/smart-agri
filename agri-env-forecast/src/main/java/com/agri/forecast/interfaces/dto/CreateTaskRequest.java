package com.agri.forecast.interfaces.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;

/**
 * 创建推演任务请求
 */
@Data
@Schema(description = "创建环境推演任务")
public class CreateTaskRequest {

    @NotNull
    @Schema(description = "地块ID", example = "1")
    private Long parcelId;

    @Schema(description = "推演时长（小时）：6/12/24", example = "24")
    private Integer horizonHours = 24;

    @Schema(description = "情景：NORMAL / CONSERVATIVE / ENERGY_SAVING", example = "NORMAL")
    private String scenario = "NORMAL";
}
