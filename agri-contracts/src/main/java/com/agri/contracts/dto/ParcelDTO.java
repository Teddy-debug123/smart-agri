package com.agri.contracts.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 地块台账 DTO（聚合根 LandParcel 对外契约）
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class ParcelDTO {

    private Long id;
    private String parcelNo;
    private Long farmId;
    private Long userId;
    private String name;
    private BigDecimal area;
    private String address;
    private String cropType;
    private Integer farmType;
    private String soilType;
    private String irrigationType;
    private Integer status;
    private BigDecimal longitude;
    private BigDecimal latitude;
    private Integer version;
    private String source;
    private String traceId;
    private String createdBy;
    private String updatedBy;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
