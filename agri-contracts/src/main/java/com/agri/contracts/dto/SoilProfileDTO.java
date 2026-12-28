package com.agri.contracts.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 土壤基础元数据 DTO
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class SoilProfileDTO {

    private Long id;
    private Long parcelId;
    private String soilType;
    private BigDecimal ph;
    private BigDecimal organicMatter;
    private BigDecimal nitrogen;
    private BigDecimal phosphorus;
    private BigDecimal potassium;
    private BigDecimal moisture;
    private String samplingDepth;
    private LocalDateTime samplingTime;
    private Integer version;
    private String source;
    private String traceId;
    private String createdBy;
    private String updatedBy;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
