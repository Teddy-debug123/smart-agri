package com.agri.suitability.application.assembler;

import com.agri.contracts.dto.AssessmentDTO;
import com.agri.contracts.dto.CropProfileDTO;
import com.agri.contracts.dto.CropScoreDTO;
import com.agri.contracts.dto.DimensionScoreDTO;
import com.agri.contracts.dto.RiskWarningDTO;
import com.agri.contracts.dto.ZoningAdviceDTO;
import com.agri.suitability.domain.model.CropSuitabilityProfile;
import com.agri.suitability.domain.model.SuitabilityAssessment;
import com.agri.suitability.domain.model.SuitabilityRisk;
import com.agri.suitability.infrastructure.persistence.mapper.SuitabilityRiskMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 适宜性评估领域对象 ↔ 契约 DTO 装配器
 */
@Slf4j
@Component
public class AssessmentAssembler {

    private final SuitabilityRiskMapper riskMapper;
    private final ObjectMapper objectMapper;

    public AssessmentAssembler(SuitabilityRiskMapper riskMapper, ObjectMapper objectMapper) {
        this.riskMapper = riskMapper;
        this.objectMapper = objectMapper;
    }

    public AssessmentDTO toDTO(SuitabilityAssessment e) {
        if (e == null) {
            return null;
        }
        AssessmentDTO dto = new AssessmentDTO();
        dto.setId(e.getId());
        dto.setAssessmentNo(e.getAssessmentNo());
        dto.setParcelId(e.getParcelId());
        dto.setFarmId(e.getFarmId() == null ? e.getParcelId() : e.getFarmId());
        dto.setParcelName(e.getParcelName());
        dto.setCurrentCrop(e.getCurrentCrop());
        dto.setPrimaryCrop(e.getPrimaryCrop());
        dto.setTotalScore(e.getTotalScore());
        dto.setGrade(e.getGrade());
        dto.setRiskLevel(e.getRiskLevel());
        dto.setRiskCount(e.getRiskCount());
        dto.setRecommendedCrop(e.getRecommendedCrop());
        dto.setZoneType(e.getZoneType());
        dto.setDimensions(parseDimensions(e.getDimensionScores()));
        dto.setRanking(parseRanking(e.getCropRanking()));
        dto.setRisks(loadRisks(e.getId()));
        dto.setAdvice(e.getAdvice());
        dto.setResourceDataVersion(e.getResourceDataVersion());
        dto.setSnapshotId(e.getSnapshotId());
        dto.setTriggerType(e.getTriggerType());
        dto.setTraceId(e.getTraceId());
        dto.setCreateTime(e.getCreateTime());
        dto.setAssessmentVersion(e.getVersion());
        return dto;
    }

    public List<RiskWarningDTO> loadRisks(Long assessmentId) {
        if (assessmentId == null) {
            return Collections.emptyList();
        }
        List<SuitabilityRisk> risks = riskMapper.selectList(new LambdaQueryWrapper<SuitabilityRisk>()
                .eq(SuitabilityRisk::getAssessmentId, assessmentId)
                .orderByAsc(SuitabilityRisk::getId));
        return risks.stream().map(r -> {
            RiskWarningDTO dto = new RiskWarningDTO();
            dto.setRiskCode(r.getRiskCode());
            dto.setRiskType(r.getRiskType());
            dto.setLevel(r.getLevel());
            dto.setMetricCode(r.getMetricCode());
            dto.setMetricName(r.getMetricName());
            dto.setCurrentValue(r.getCurrentValue());
            dto.setThresholdDesc(r.getThresholdDesc());
            dto.setMessage(r.getMessage());
            dto.setSuggestion(r.getSuggestion());
            return dto;
        }).collect(Collectors.toList());
    }

    public List<DimensionScoreDTO> parseDimensions(String json) {
        if (json == null || json.isEmpty()) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<DimensionScoreDTO>>() {
            });
        } catch (Exception e) {
            log.warn("维度得分 JSON 解析失败: {}", e.getMessage());
            return new ArrayList<>();
        }
    }

    public List<CropScoreDTO> parseRanking(String json) {
        if (json == null || json.isEmpty()) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<CropScoreDTO>>() {
            });
        } catch (Exception e) {
            log.warn("作物排名 JSON 解析失败: {}", e.getMessage());
            return new ArrayList<>();
        }
    }

    public CropProfileDTO toCropDTO(CropSuitabilityProfile p) {
        CropProfileDTO dto = new CropProfileDTO();
        dto.setId(p.getId());
        dto.setCropCode(p.getCropCode());
        dto.setCropName(p.getCropName());
        dto.setCategory(p.getCategory());
        dto.setTempOptMin(p.getTempOptMin());
        dto.setTempOptMax(p.getTempOptMax());
        dto.setTempAbsMin(p.getTempAbsMin());
        dto.setTempAbsMax(p.getTempAbsMax());
        dto.setHumidityOptMin(p.getHumidityOptMin());
        dto.setHumidityOptMax(p.getHumidityOptMax());
        dto.setHumidityAbsMin(p.getHumidityAbsMin());
        dto.setHumidityAbsMax(p.getHumidityAbsMax());
        dto.setSoilMoistureOptMin(p.getSoilMoistureOptMin());
        dto.setSoilMoistureOptMax(p.getSoilMoistureOptMax());
        dto.setSoilMoistureAbsMin(p.getSoilMoistureAbsMin());
        dto.setSoilMoistureAbsMax(p.getSoilMoistureAbsMax());
        dto.setLightOptMin(p.getLightOptMin());
        dto.setLightOptMax(p.getLightOptMax());
        dto.setLightAbsMin(p.getLightAbsMin());
        dto.setLightAbsMax(p.getLightAbsMax());
        dto.setPhOptMin(p.getPhOptMin());
        dto.setPhOptMax(p.getPhOptMax());
        dto.setPhAbsMin(p.getPhAbsMin());
        dto.setPhAbsMax(p.getPhAbsMax());
        dto.setCo2OptMin(p.getCo2OptMin());
        dto.setCo2OptMax(p.getCo2OptMax());
        dto.setCo2AbsMin(p.getCo2AbsMin());
        dto.setCo2AbsMax(p.getCo2AbsMax());
        dto.setOmOptMin(p.getOmOptMin());
        dto.setOmOptMax(p.getOmOptMax());
        dto.setOmAbsMin(p.getOmAbsMin());
        dto.setOmAbsMax(p.getOmAbsMax());
        dto.setWeightTemp(p.getWeightTemp());
        dto.setWeightHumidity(p.getWeightHumidity());
        dto.setWeightSoilMoisture(p.getWeightSoilMoisture());
        dto.setWeightLight(p.getWeightLight());
        dto.setWeightPh(p.getWeightPh());
        dto.setWeightCo2(p.getWeightCo2());
        dto.setWeightOm(p.getWeightOm());
        dto.setDescription(p.getDescription());
        dto.setEnabled(p.getEnabled());
        return dto;
    }

    public ZoningAdviceDTO toZoning(AssessmentDTO assessment) {
        ZoningAdviceDTO zoning = new ZoningAdviceDTO();
        zoning.setParcelId(assessment.getParcelId());
        zoning.setParcelName(assessment.getParcelName());
        zoning.setCurrentCrop(assessment.getCurrentCrop());
        zoning.setRecommendedCrop(assessment.getRecommendedCrop());
        zoning.setZoneType(assessment.getZoneType());
        zoning.setAdvice(assessment.getAdvice());
        zoning.setRanking(assessment.getRanking());
        zoning.setResourceDataVersion(assessment.getResourceDataVersion());
        zoning.setGeneratedAt(assessment.getCreateTime());
        if (assessment.getRanking() != null && !assessment.getRanking().isEmpty()) {
            CropScoreDTO top = assessment.getRanking().get(0);
            zoning.setRecommendedScore(top.getTotalScore());
        }
        return zoning;
    }
}
