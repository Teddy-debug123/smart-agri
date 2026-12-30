package com.agri.stress.infrastructure.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.time.LocalDate;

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
