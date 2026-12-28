package com.agri.suitability.application;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.agri.common.util.UserContext;
import com.agri.contracts.common.ApiResponse;
import com.agri.contracts.common.ErrorCode;
import com.agri.contracts.dto.AssessmentDTO;
import com.agri.contracts.dto.CropScoreDTO;
import com.agri.contracts.dto.DimensionScoreDTO;
import com.agri.contracts.dto.ParcelBaselineDTO;
import com.agri.contracts.dto.RiskWarningDTO;
import com.agri.contracts.dto.SuitabilityBindingDTO;
import com.agri.contracts.event.EventTypes;
import com.agri.contracts.event.RiskWarningPayload;
import com.agri.contracts.event.SuitabilityEvaluatedPayload;
import com.agri.contracts.exception.ApiException;
import com.agri.suitability.application.assembler.AssessmentAssembler;
import com.agri.suitability.domain.model.CropSuitabilityProfile;
import com.agri.suitability.domain.model.Grade;
import com.agri.suitability.domain.model.IdempotentRecord;
import com.agri.suitability.domain.model.SuitabilityAssessment;
import com.agri.suitability.domain.model.SuitabilityRisk;
import com.agri.suitability.domain.service.CropEvaluation;
import com.agri.suitability.domain.service.ResourceIndicators;
import com.agri.suitability.domain.service.ScoringEngine;
import com.agri.suitability.infrastructure.client.ResourceClient;
import com.agri.suitability.infrastructure.mq.EventPublisher;
import com.agri.suitability.infrastructure.persistence.mapper.IdempotentRecordMapper;
import com.agri.suitability.infrastructure.persistence.mapper.SuitabilityAssessmentMapper;
import com.agri.suitability.infrastructure.persistence.mapper.SuitabilityRiskMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 适宜性评估命令服务：拉取资源基线 → 评分/区划/风险计算 → 落库 → Feign 回写绑定 → 发布领域事件
 */
@Slf4j
@Service
public class AssessmentCommandService {

    private final ResourceClient resourceClient;
    private final CropProfileService cropProfileService;
    private final ScoringEngine scoringEngine;
    private final SuitabilityAssessmentMapper assessmentMapper;
    private final SuitabilityRiskMapper riskMapper;
    private final IdempotentRecordMapper idempotentRecordMapper;
    private final EventPublisher eventPublisher;
    private final AssessmentAssembler assembler;
    private final ObjectMapper objectMapper;

    public AssessmentCommandService(ResourceClient resourceClient, CropProfileService cropProfileService,
                                    ScoringEngine scoringEngine, SuitabilityAssessmentMapper assessmentMapper,
                                    SuitabilityRiskMapper riskMapper, IdempotentRecordMapper idempotentRecordMapper,
                                    EventPublisher eventPublisher, AssessmentAssembler assembler,
                                    ObjectMapper objectMapper) {
        this.resourceClient = resourceClient;
        this.cropProfileService = cropProfileService;
        this.scoringEngine = scoringEngine;
        this.assessmentMapper = assessmentMapper;
        this.riskMapper = riskMapper;
        this.idempotentRecordMapper = idempotentRecordMapper;
        this.eventPublisher = eventPublisher;
        this.assembler = assembler;
        this.objectMapper = objectMapper;
    }

    /**
     * 带 Idempotency-Key 的命令入口，重复请求返回首次评估结果
     */
    @Transactional(rollbackFor = Exception.class)
    public AssessmentDTO evaluateIdempotent(Long parcelId, String cropName, String triggerType, boolean force,
                                            String idempotencyKey) {
        if (StrUtil.isBlank(idempotencyKey)) {
            return doEvaluate(parcelId, cropName, triggerType, force);
        }
        IdempotentRecord record = idempotentRecordMapper.selectOne(new LambdaQueryWrapper<IdempotentRecord>()
                .eq(IdempotentRecord::getIdempotencyKey, idempotencyKey).last("limit 1"));
        if (record != null && "DONE".equals(record.getStatus())) {
            SuitabilityAssessment existing = findByAssessmentNo(record.getResultRef());
            if (existing != null) {
                log.info("幂等命中，返回历史评估结果 key={}, assessmentNo={}", idempotencyKey, record.getResultRef());
                return assembler.toDTO(existing);
            }
        }
        if (record == null) {
            record = new IdempotentRecord();
            record.setIdempotencyKey(idempotencyKey);
            record.setRequestType("ASSESS");
            record.setStatus("PROCESSING");
            record.setCreateTime(LocalDateTime.now());
            record.setUpdateTime(LocalDateTime.now());
            try {
                idempotentRecordMapper.insert(record);
            } catch (DuplicateKeyException e) {
                throw new ApiException(ErrorCode.CONFLICT, "相同幂等键请求正在处理中，请稍后重试");
            }
        }
        try {
            AssessmentDTO dto = doEvaluate(parcelId, cropName, triggerType, force);
            record.setStatus("DONE");
            record.setResultRef(dto.getAssessmentNo());
            record.setUpdateTime(LocalDateTime.now());
            idempotentRecordMapper.updateById(record);
            return dto;
        } catch (RuntimeException e) {
            idempotentRecordMapper.deleteById(record.getId());
            throw e;
        }
    }

    /**
     * 核心评估流程
     */
    @Transactional(rollbackFor = Exception.class)
    public AssessmentDTO evaluate(Long parcelId, String cropName, String triggerType, boolean force, String ignoredKey) {
        return doEvaluate(parcelId, cropName, triggerType, force);
    }

    private AssessmentDTO doEvaluate(Long parcelId, String cropName, String triggerType, boolean force) {
        if (parcelId == null) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "地块ID不能为空");
        }
        ParcelBaselineDTO baseline = fetchBaseline(parcelId);
        if (baseline.getParcel() == null) {
            throw new ApiException(ErrorCode.ASSESSMENT_FAILED, "资源基线缺少地块信息 parcelId=" + parcelId);
        }
        List<CropSuitabilityProfile> profiles = cropProfileService.listEnabledEntities();
        if (profiles.isEmpty()) {
            throw new ApiException(ErrorCode.ASSESSMENT_FAILED, "未配置作物适宜性参数，请先初始化 t_crop_suitability_profile");
        }
        ResourceIndicators indicators = scoringEngine.buildIndicators(baseline);
        List<CropEvaluation> evaluations = profiles.stream()
                .map(p -> scoringEngine.evaluate(p, indicators))
                .sorted(Comparator.comparing(CropEvaluation::getTotalScore).reversed())
                .collect(Collectors.toList());

        String desiredPrimary = StrUtil.isNotBlank(cropName) ? cropName.trim() : baseline.getParcel().getCropType();
        CropEvaluation primary = evaluations.stream()
                .filter(e -> matchesCrop(e.getProfile(), desiredPrimary))
                .findFirst().orElse(evaluations.get(0));

        // 数据版本幂等：基线版本与主作物未变化时跳过重算（定时核对/事件重复触发保护）
        SuitabilityAssessment latest = latestAssessment(parcelId);
        if (!force && latest != null
                && Objects.equals(latest.getResourceDataVersion(), baseline.getDataVersion())
                && Objects.equals(latest.getPrimaryCrop(), primary.getProfile().getCropName())) {
            log.info("资源基线未变化，跳过重算 parcelId={}, assessmentNo={}", parcelId, latest.getAssessmentNo());
            return assembler.toDTO(latest);
        }

        return persistAndDispatch(parcelId, baseline, evaluations, primary, triggerType);
    }

    private AssessmentDTO persistAndDispatch(Long parcelId, ParcelBaselineDTO baseline,
                                             List<CropEvaluation> evaluations, CropEvaluation primary,
                                             String triggerType) {
        String traceId = MDC.get("traceId");
        String operator = StrUtil.blankToDefault(UserContext.getUsername(), "system");
        LocalDateTime now = LocalDateTime.now();
        String assessmentNo = "AS" + now.format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + IdUtil.fastSimpleUUID().substring(0, 6).toUpperCase();

        List<CropScoreDTO> ranking = new ArrayList<>();
        for (int i = 0; i < evaluations.size(); i++) {
            CropEvaluation e = evaluations.get(i);
            CropScoreDTO score = new CropScoreDTO();
            score.setCropCode(e.getProfile().getCropCode());
            score.setCropName(e.getProfile().getCropName());
            score.setTotalScore(e.getTotalScore());
            score.setGrade(e.getGrade());
            score.setRecommended(i == 0);
            ranking.add(score);
        }
        CropEvaluation top = evaluations.get(0);
        String zoneType = Grade.valueOf(top.getGrade()).toZoneType();
        String advice = buildAdvice(primary, top, ranking, evaluations.get(0).getRisks());

        SuitabilityAssessment entity = new SuitabilityAssessment();
        entity.setAssessmentNo(assessmentNo);
        entity.setParcelId(parcelId);
        entity.setFarmId(baseline.getParcel().getFarmId() == null ? parcelId : baseline.getParcel().getFarmId());
        entity.setParcelName(baseline.getParcel().getName());
        entity.setCurrentCrop(baseline.getParcel().getCropType());
        entity.setPrimaryCrop(primary.getProfile().getCropName());
        entity.setTotalScore(primary.getTotalScore());
        entity.setGrade(primary.getGrade());
        entity.setRiskLevel(primary.getRiskLevel());
        entity.setRiskCount(primary.getRisks() == null ? 0 : primary.getRisks().size());
        entity.setRecommendedCrop(top.getProfile().getCropName());
        entity.setZoneType(zoneType);
        entity.setDimensionScores(toJson(primary.getDimensions()));
        entity.setCropRanking(toJson(ranking));
        entity.setAdvice(advice);
        entity.setResourceDataVersion(baseline.getDataVersion());
        entity.setSnapshotId(baseline.getSnapshotId());
        entity.setTriggerType(StrUtil.blankToDefault(triggerType, "MANUAL"));
        entity.setBaselineJson(safeJson(baseline));
        entity.setTraceId(traceId);
        entity.setSource(EventTypes.SOURCE_SUITABILITY);
        entity.setCreatedBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        entity.setVersion(1);
        entity.setDeleted(0);
        assessmentMapper.insert(entity);

        List<SuitabilityRisk> riskEntities = new ArrayList<>();
        if (primary.getRisks() != null) {
            for (RiskWarningDTO r : primary.getRisks()) {
                SuitabilityRisk risk = new SuitabilityRisk();
                risk.setAssessmentId(entity.getId());
                risk.setParcelId(parcelId);
                risk.setCropName(primary.getProfile().getCropName());
                risk.setRiskCode(r.getRiskCode());
                risk.setRiskType(r.getRiskType());
                risk.setLevel(r.getLevel());
                risk.setMetricCode(r.getMetricCode());
                risk.setMetricName(r.getMetricName());
                risk.setCurrentValue(r.getCurrentValue());
                risk.setThresholdDesc(r.getThresholdDesc());
                risk.setMessage(r.getMessage());
                risk.setSuggestion(r.getSuggestion());
                risk.setCreateTime(now);
                riskMapper.insert(risk);
                riskEntities.add(risk);
            }
        }

        // 1) 同步回写绑定到 agri-resource（失败不阻断，由下方领域事件兜底补偿）
        SuitabilityBindingDTO binding = new SuitabilityBindingDTO();
        binding.setParcelId(parcelId);
        binding.setAssessmentId(entity.getId());
        binding.setAssessmentNo(assessmentNo);
        binding.setCropName(entity.getPrimaryCrop());
        binding.setTotalScore(entity.getTotalScore());
        binding.setGrade(entity.getGrade());
        binding.setRiskLevel(entity.getRiskLevel());
        binding.setRiskCount(entity.getRiskCount());
        binding.setRecommendedCrop(entity.getRecommendedCrop());
        binding.setZoneType(entity.getZoneType());
        binding.setEvaluatedAt(now);
        binding.setAssessmentVersion(entity.getVersion());
        binding.setSource("FEIGN");
        try {
            ApiResponse<SuitabilityBindingDTO> bindResp = resourceClient.bindSuitability(parcelId, binding);
            if (bindResp == null || bindResp.getCode() == null || bindResp.getCode() != 200) {
                log.warn("评估绑定 Feign 回写未成功 parcelId={}, resp={}，等待事件补偿", parcelId,
                        bindResp == null ? "null" : bindResp.getMsg());
            }
        } catch (Exception e) {
            log.warn("评估绑定 Feign 回写异常 parcelId={}, err={}，等待事件补偿", parcelId, e.getMessage());
        }

        // 2) 发布评估完成事件（资源服务消费做幂等兜底绑定）
        SuitabilityEvaluatedPayload evaluated = new SuitabilityEvaluatedPayload();
        evaluated.setParcelId(parcelId);
        evaluated.setAssessmentId(entity.getId());
        evaluated.setAssessmentNo(assessmentNo);
        evaluated.setCropName(entity.getPrimaryCrop());
        evaluated.setTotalScore(entity.getTotalScore());
        evaluated.setGrade(entity.getGrade());
        evaluated.setRiskLevel(entity.getRiskLevel());
        evaluated.setRiskCount(entity.getRiskCount());
        evaluated.setRecommendedCrop(entity.getRecommendedCrop());
        evaluated.setZoneType(entity.getZoneType());
        evaluated.setEvaluatedAt(now);
        evaluated.setAssessmentVersion(entity.getVersion());
        eventPublisher.publish(EventTypes.SUITABILITY_EVALUATED, evaluated);

        // 3) 存在风险时发布风险预警事件
        if (!riskEntities.isEmpty()) {
            RiskWarningPayload riskPayload = new RiskWarningPayload();
            riskPayload.setParcelId(parcelId);
            riskPayload.setAssessmentId(entity.getId());
            riskPayload.setAssessmentNo(assessmentNo);
            riskPayload.setCropName(entity.getPrimaryCrop());
            riskPayload.setOverallRiskLevel(entity.getRiskLevel());
            riskPayload.setRiskCount(riskEntities.size());
            riskPayload.setRisks(primary.getRisks());
            riskPayload.setEvaluatedAt(now);
            eventPublisher.publish(EventTypes.RISK_WARNING, riskPayload);
        }

        log.info("适宜性评估完成 parcelId={}, assessmentNo={}, primaryCrop={}, score={}, grade={}, risks={}, trigger={}",
                parcelId, assessmentNo, entity.getPrimaryCrop(), entity.getTotalScore(), entity.getGrade(),
                entity.getRiskCount(), entity.getTriggerType());
        return assembler.toDTO(entity);
    }

    private ParcelBaselineDTO fetchBaseline(Long parcelId) {
        ApiResponse<ParcelBaselineDTO> resp;
        try {
            resp = resourceClient.baseline(parcelId);
        } catch (Exception e) {
            throw new ApiException(ErrorCode.DEPENDENCY_DEGRADED, "资源服务调用失败：" + e.getMessage());
        }
        if (resp == null) {
            throw new ApiException(ErrorCode.DEPENDENCY_DEGRADED, "资源服务无响应");
        }
        if (resp.getData() == null) {
            if (Integer.valueOf(ErrorCode.DEPENDENCY_DEGRADED.getCode()).equals(resp.getCode())) {
                throw new ApiException(ErrorCode.DEPENDENCY_DEGRADED, resp.getMsg());
            }
            if (Integer.valueOf(ErrorCode.NOT_FOUND.getCode()).equals(resp.getCode())) {
                throw new ApiException(ErrorCode.NOT_FOUND, resp.getMsg());
            }
            throw new ApiException(ErrorCode.ASSESSMENT_FAILED, StrUtil.blankToDefault(resp.getMsg(), "资源基线拉取失败"));
        }
        if (resp.getCode() != null && resp.getCode() != 200) {
            throw new ApiException(resp.getCode(), resp.getMsg());
        }
        return resp.getData();
    }

    private SuitabilityAssessment latestAssessment(Long parcelId) {
        List<SuitabilityAssessment> list = assessmentMapper.selectList(new LambdaQueryWrapper<SuitabilityAssessment>()
                .eq(SuitabilityAssessment::getParcelId, parcelId)
                .orderByDesc(SuitabilityAssessment::getCreateTime)
                .orderByDesc(SuitabilityAssessment::getId)
                .last("limit 1"));
        return list.isEmpty() ? null : list.get(0);
    }

    private SuitabilityAssessment findByAssessmentNo(String assessmentNo) {
        if (StrUtil.isBlank(assessmentNo)) {
            return null;
        }
        return assessmentMapper.selectOne(new LambdaQueryWrapper<SuitabilityAssessment>()
                .eq(SuitabilityAssessment::getAssessmentNo, assessmentNo).last("limit 1"));
    }

    private boolean matchesCrop(CropSuitabilityProfile profile, String crop) {
        if (StrUtil.isBlank(crop)) {
            return false;
        }
        return crop.equals(profile.getCropName()) || crop.equalsIgnoreCase(profile.getCropCode());
    }

    private String buildAdvice(CropEvaluation primary, CropEvaluation top, List<CropScoreDTO> ranking,
                               List<RiskWarningDTO> topRisks) {
        StringBuilder sb = new StringBuilder();
        sb.append("主评作物").append(primary.getProfile().getCropName())
                .append("综合得分").append(primary.getTotalScore())
                .append("（").append(Grade.valueOf(primary.getGrade()).getLabel()).append("）");
        sb.append("；建议主推").append(top.getProfile().getCropName())
                .append("（").append(top.getTotalScore()).append("分，")
                .append(Grade.valueOf(top.getGrade()).getLabel()).append("）");
        if (ranking.size() > 1) {
            sb.append("，备选").append(ranking.get(1).getCropName())
                    .append("（").append(ranking.get(1).getTotalScore()).append("分）");
        }
        sb.append("。");
        if (topRisks == null || topRisks.isEmpty()) {
            sb.append("当前资源指标均处于适宜区间，建议保持现有水肥与温光管理。");
        } else {
            RiskWarningDTO first = topRisks.get(0);
            sb.append("重点关注：").append(first.getMessage()).append("，建议").append(first.getSuggestion()).append("。");
        }
        String advice = sb.toString();
        return advice.length() > 480 ? advice.substring(0, 480) : advice;
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            log.warn("评估结果序列化失败: {}", e.getMessage());
            return "[]";
        }
    }

    private String safeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return null;
        }
    }
}
