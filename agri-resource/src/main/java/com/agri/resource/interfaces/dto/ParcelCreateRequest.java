package com.agri.resource.interfaces.dto;

import lombok.Data;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * 创建地块命令
 */
@Data
public class ParcelCreateRequest {

    private String parcelNo;
    @NotBlank(message = "地块名称不能为空")
    private String name;
    @NotNull(message = "面积不能为空")
    @DecimalMin(value = "0.01", message = "面积必须大于0")
    private BigDecimal area;
    private String address;
    private String cropType;
    private Integer farmType;
    private String soilType;
    private String irrigationType;
    private Integer status;
    private BigDecimal longitude;
    private BigDecimal latitude;
    private Long userId;
    private Long farmId;
}
