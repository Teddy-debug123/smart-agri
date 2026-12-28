package com.agri.suitability.domain.service;

import com.agri.contracts.dto.DimensionScoreDTO;
import com.agri.contracts.dto.RiskWarningDTO;
import com.agri.suitability.domain.model.CropSuitabilityProfile;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 单作物评估结果值对象
 */
@Data
public class CropEvaluation {

    private CropSuitabilityProfile profile;
    private BigDecimal totalScore;
    private String grade;
    private List<DimensionScoreDTO> dimensions;
    private List<RiskWarningDTO> risks;
    private String riskLevel;
}
