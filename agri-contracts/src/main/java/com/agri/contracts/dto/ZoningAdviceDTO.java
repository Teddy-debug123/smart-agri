package com.agri.contracts.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class ZoningAdviceDTO {

    private Long parcelId;
    private String parcelName;
    private String currentCrop;
    private String recommendedCrop;
    private BigDecimal recommendedScore;

    private String zoneType;
    private String advice;
    private List<CropScoreDTO> ranking;
    private String resourceDataVersion;
    private LocalDateTime generatedAt;
}
