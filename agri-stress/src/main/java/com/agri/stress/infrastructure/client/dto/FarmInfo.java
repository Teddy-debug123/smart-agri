package com.agri.stress.infrastructure.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.math.BigDecimal;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class FarmInfo {

    private Long id;
    private Long userId;
    private String name;
    private BigDecimal area;
    private String address;
    private String cropType;

    private Integer farmType;
}
