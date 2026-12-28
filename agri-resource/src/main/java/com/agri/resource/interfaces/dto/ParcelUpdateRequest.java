package com.agri.resource.interfaces.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 更新地块命令（version 可选，传入时做乐观锁校验）
 */
@Data
public class ParcelUpdateRequest {

    private String parcelNo;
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
}
