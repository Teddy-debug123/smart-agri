package com.agri.resource.domain.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("t_weather_metadata")
public class WeatherObservation {

    @TableId(type = IdType.AUTO)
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
