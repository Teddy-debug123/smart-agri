package com.agri.resource.interfaces.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 兼容原 t_sensor_data 返回结构（前端与 agri-alert Feign 依赖此字段契约）
 */
@Data
public class LegacySensorDataDTO {

    private Long id;
    private String deviceNo;
    private Long farmId;
    /** 中文指标名：温度/湿度/土壤湿度/光照/CO2/土壤pH */
    private String metric;
    private BigDecimal value;
    private String unit;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime collectTime;
}
