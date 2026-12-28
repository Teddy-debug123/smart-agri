package com.agri.resource.interfaces.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 环境指标上报命令（兼容原 /data/report 字段：farmId + metric 中文名）
 */
@Data
public class EnvMetricReportRequest {

    @NotBlank(message = "设备编号不能为空")
    private String deviceNo;
    private Long farmId;
    private Long parcelId;
    @NotBlank(message = "指标不能为空")
    private String metric;
    @NotNull(message = "指标值不能为空")
    private BigDecimal value;
    private String unit;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime collectTime;
}
