package com.agri.contracts.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class EnvMetricDTO {

    private Long id;
    private Long parcelId;
    private Long farmId;
    private String deviceNo;
    private String metricCode;
    private String metricName;
    private BigDecimal value;
    private String unit;
    private LocalDateTime collectTime;
    private Integer quality;
    private Integer version;
    private String source;
    private String traceId;
    private String createdBy;
    private LocalDateTime createTime;
}
