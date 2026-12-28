package com.agri.resource.interfaces.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import javax.validation.constraints.DecimalMax;
import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 土壤基础元数据命令
 */
@Data
public class SoilProfileRequest {

    @NotNull(message = "地块ID不能为空")
    private Long parcelId;
    private String soilType;
    @DecimalMin(value = "0", message = "pH 不能小于0")
    @DecimalMax(value = "14", message = "pH 不能大于14")
    private BigDecimal ph;
    private BigDecimal organicMatter;
    private BigDecimal nitrogen;
    private BigDecimal phosphorus;
    private BigDecimal potassium;
    private BigDecimal moisture;
    private String samplingDepth;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime samplingTime;
}
