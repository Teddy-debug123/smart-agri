package com.agri.contracts.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 种植区划研判结果 DTO
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class ZoningAdviceDTO {

    private Long parcelId;
    private String parcelName;
    private String currentCrop;
    private String recommendedCrop;
    private BigDecimal recommendedScore;
    /** OPTIMAL/SUITABLE/MARGINAL/UNSUITABLE */
    private String zoneType;
    private String advice;
    private List<CropScoreDTO> ranking;
    private String resourceDataVersion;
    private LocalDateTime generatedAt;
}
