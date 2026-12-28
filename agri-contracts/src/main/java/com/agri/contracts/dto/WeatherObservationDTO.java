package com.agri.contracts.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 气象环境基础元数据 DTO
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class WeatherObservationDTO {

    private Long id;
    private Long parcelId;
    private BigDecimal temperature;
    private BigDecimal humidity;
    private BigDecimal rainfall;
    private BigDecimal lightIntensity;
    private BigDecimal windSpeed;
    private BigDecimal co2;
    private LocalDateTime collectTime;
    private Integer version;
    private String source;
    private String traceId;
    private String createdBy;
    private LocalDateTime createTime;
}
