package com.agri.resource.interfaces.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import javax.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 气象环境基础元数据命令
 */
@Data
public class WeatherObservationRequest {

    @NotNull(message = "地块ID不能为空")
    private Long parcelId;
    private BigDecimal temperature;
    private BigDecimal humidity;
    private BigDecimal rainfall;
    private BigDecimal lightIntensity;
    private BigDecimal windSpeed;
    private BigDecimal co2;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime collectTime;
}
