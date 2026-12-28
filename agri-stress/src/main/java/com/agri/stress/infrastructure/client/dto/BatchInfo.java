package com.agri.stress.infrastructure.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.time.LocalDate;

/**
 * agri-farm 种植批次（只读）
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class BatchInfo {

    private Long id;
    private Long farmId;
    private String cropName;
    private String variety;
    private LocalDate plantDate;
    private LocalDate harvestDate;
    private Integer status;
}
