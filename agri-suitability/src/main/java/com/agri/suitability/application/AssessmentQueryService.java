package com.agri.suitability.application;

import com.agri.contracts.common.ErrorCode;
import com.agri.contracts.common.PageQuery;
import com.agri.contracts.common.PageResult;
import com.agri.contracts.dto.AssessmentDTO;
import com.agri.contracts.dto.AssessmentSummaryDTO;
import com.agri.contracts.dto.CropProfileDTO;
import com.agri.contracts.dto.RiskWarningDTO;
import com.agri.contracts.dto.ZoningAdviceDTO;
import com.agri.contracts.exception.ApiException;
import com.agri.suitability.application.assembler.AssessmentAssembler;
import com.agri.suitability.domain.model.SuitabilityAssessment;
import com.agri.suitability.infrastructure.persistence.mapper.SuitabilityAssessmentMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 适宜性评估查询服务（读侧 CQRS Query）
 */
@Slf4j
@Service
public class AssessmentQueryService {

    private static final Map<String, String> SORT_WHITELIST = new LinkedHashMap<>();

    static {
        SORT_WHITELIST.put("id", "id");
        SORT_WHITELIST.put("createTime", "create_time");
        SORT_WHITELIST.put("totalScore", "total_score");
    }

    private final SuitabilityAssessmentMapper assessmentMapper;
    private final AssessmentAssembler assembler;
    private final CropProfileService cropProfileService;
    private final AssessmentCommandService commandService;

    public AssessmentQueryService(SuitabilityAssessmentMapper assessmentMapper, AssessmentAssembler assembler,
                                  CropProfileService cropProfileService, AssessmentCommandService commandService) {
        this.assessmentMapper = assessmentMapper;
        this.assembler = assembler;
        this.cropProfileService = cropProfileService;
        this.commandService = commandService;
    }

    public PageResult<AssessmentDTO> page(PageQuery query, Long parcelId, String grade, String riskLevel,
                                          String cropName) {
        int pageNo = query.safePage();
        int pageSize = query.safeSize();
        String sort = query.resolveSort(SORT_WHITELIST, "createTime,desc");
        LambdaQueryWrapper<SuitabilityAssessment> wrapper = new LambdaQueryWrapper<SuitabilityAssessment>()
                .eq(parcelId != null, SuitabilityAssessment::getParcelId, parcelId)
                .eq(grade != null && !grade.isEmpty(), SuitabilityAssessment::getGrade, grade)
                .eq(riskLevel != null && !riskLevel.isEmpty(), SuitabilityAssessment::getRiskLevel, riskLevel)
                .eq(cropName != null && !cropName.isEmpty(), SuitabilityAssessment::getPrimaryCrop, cropName)
                .last("ORDER BY " + sort);
        Page<SuitabilityAssessment> result = assessmentMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        List<AssessmentDTO> records = result.getRecords().stream()
                .map(assembler::toDTO).collect(Collectors.toList());
        return PageResult.of(records, result.getTotal(), pageNo, pageSize, sort);
    }

    public AssessmentDTO getById(Long id) {
        SuitabilityAssessment entity = assessmentMapper.selectById(id);
        if (entity == null) {
            throw new ApiException(ErrorCode.NOT_FOUND, "评估记录不存在：" + id);
        }
        return assembler.toDTO(entity);
    }

    public AssessmentDTO latestByParcel(Long parcelId) {
        SuitabilityAssessment latest = findLatestEntity(parcelId);
        return latest == null ? null : assembler.toDTO(latest);
    }

    public List<RiskWarningDTO> risksByParcel(Long parcelId) {
        SuitabilityAssessment latest = findLatestEntity(parcelId);
        if (latest == null) {
            return Collections.emptyList();
        }
        return assembler.loadRisks(latest.getId());
    }

    public ZoningAdviceDTO zoning(Long parcelId) {
        AssessmentDTO latest = latestByParcel(parcelId);
        if (latest == null) {
            // 尚无评估结果时立即基于最新资源基线评估一次
            latest = commandService.evaluate(parcelId, null, "MANUAL", false, null);
        }
        return assembler.toZoning(latest);
    }

    public List<CropProfileDTO> listCrops() {
        return cropProfileService.listDTOs();
    }

    public AssessmentSummaryDTO overview() {
        AssessmentSummaryDTO summary = new AssessmentSummaryDTO();
        Map<String, Object> overview = assessmentMapper.selectOverview();
        summary.setTotalAssessments(overview == null ? 0L : toLong(overview.get("total")));
        summary.setCoveredParcels(overview == null ? 0L : toLong(overview.get("covered_parcels")));
        Object avg = overview == null ? null : overview.get("avg_score");
        summary.setAvgScore(avg == null ? BigDecimal.ZERO : new BigDecimal(avg.toString()));
        summary.setGradeDistribution(toDistribution(assessmentMapper.selectGradeDistribution()));
        summary.setRiskDistribution(toDistribution(assessmentMapper.selectRiskDistribution()));
        return summary;
    }

    private SuitabilityAssessment findLatestEntity(Long parcelId) {
        List<SuitabilityAssessment> list = assessmentMapper.selectList(new LambdaQueryWrapper<SuitabilityAssessment>()
                .eq(SuitabilityAssessment::getParcelId, parcelId)
                .orderByDesc(SuitabilityAssessment::getCreateTime)
                .orderByDesc(SuitabilityAssessment::getId)
                .last("limit 1"));
        return list.isEmpty() ? null : list.get(0);
    }

    private Map<String, Long> toDistribution(List<Map<String, Object>> rows) {
        Map<String, Long> result = new LinkedHashMap<>();
        if (rows == null) {
            return result;
        }
        for (Map<String, Object> row : rows) {
            Object k = row.get("k");
            Object v = row.get("v");
            if (k != null) {
                result.put(k.toString(), toLong(v));
            }
        }
        return result;
    }

    private long toLong(Object value) {
        return value == null ? 0L : Long.parseLong(value.toString());
    }
}
