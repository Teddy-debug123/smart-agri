package com.agri.contracts.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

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
