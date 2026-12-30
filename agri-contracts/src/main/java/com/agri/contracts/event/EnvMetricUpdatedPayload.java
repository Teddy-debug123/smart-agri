package com.agri.contracts.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class EnvMetricUpdatedPayload {

    private Long metricId;
    private Long parcelId;
    private String deviceNo;
    private String metricCode;
    private String metricName;
    private BigDecimal value;
    private String unit;
    private LocalDateTime collectTime;
}
