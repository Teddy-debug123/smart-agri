package com.agri.contracts.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 地块资源变更事件负载
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class ParcelUpdatedPayload {

    private Long parcelId;
    private String parcelNo;
    /** CREATE / UPDATE / DELETE / SOIL_UPDATE / WEATHER_UPDATE */
    private String changeType;
    private Integer version;
    private String name;
    private BigDecimal area;
    private String cropType;
    private Integer farmType;
    private String soilType;
    private Long snapshotId;
    private LocalDateTime occurredAt;
}
