package com.agri.stress.infrastructure.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.math.BigDecimal;

/**
 * agri-farm 地块信息（只读）
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class FarmInfo {

    private Long id;
    private Long userId;
    private String name;
    private BigDecimal area;
    private String address;
    private String cropType;
    /** 1-大田 2-大棚 3-果园 */
    private Integer farmType;
}
