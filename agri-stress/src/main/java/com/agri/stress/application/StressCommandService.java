package com.agri.stress.application;

import com.agri.stress.domain.model.StressDiagnosis;
import com.agri.stress.domain.model.StressEventRecord;
import com.agri.stress.domain.model.StressLevel;
import com.agri.stress.domain.model.StressPrescription;
import com.agri.stress.domain.model.StressType;
import com.agri.stress.domain.service.AccumulatedStressEngine;
import com.agri.stress.domain.service.MetricSample;
import com.agri.stress.domain.service.StressEventResult;
import com.agri.stress.domain.service.StressOutcome;
import com.agri.stress.domain.service.ToleranceCatalog;
import com.agri.stress.infrastructure.client.AlertClient;
import com.agri.stress.infrastructure.config.StressToleranceProperties;
import com.agri.stress.infrastructure.mq.StressEventPublisher;
import com.agri.stress.infrastructure.persistence.mapper.StressDiagnosisMapper;
import com.agri.stress.infrastructure.persistence.mapper.StressEventMapper;
import com.agri.stress.interfaces.dto.DiagnoseRequest;
import com.agri.stress.interfaces.dto.DiagnosisVO;
import com.agri.stress.interfaces.dto.PredictRequest;
import com.agri.stress.interfaces.dto.PredictionVO;
import com.agri.contracts.common.ErrorCode;
import com.agri.contracts.event.EventTypes;
import com.agri.contracts.exception.ApiException;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 胁迫诊断命令服务（写侧）：实时流式诊断、回溯复盘、预胁迫推演、告警推送与快照回写
 */
@Slf4j
@Service
public class StressCommandService {

    private static final DateTimeFormatter NO_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final StressContextService contextService;
    private final AccumulatedStressEngine engine;
    private final ToleranceCatalog toleranceCatalog;
    private final StressPrescriptionService prescriptionService;
    private final StressDiagnosisMapper diagnosisMapper;
    private final StressEventMapper eventMapper;
    private final StressEventPublisher eventPublisher;
    private final AlertClient alertClient;
    private final StressToleranceProperties properties;
    private final ObjectMapper objectMapper;

    public StressCommandService(StressContextService contextService, AccumulatedStressEngine engine,
                                ToleranceCatalog toleranceCatalog, StressPrescriptionService prescriptionService,
                                StressDiagnosisMapper diagnosisMapper, StressEventMapper eventMapper,
                                StressEventPublisher eventPublisher, AlertClient alertClient,
                                StressToleranceProperties properties, ObjectMapper objectMapper) {
        this.contextService = contextService;
        this.engine = engine;
        this.toleranceCatalog = toleranceCatalog;
        this.prescriptionService = prescriptionService;
        this.diagnosisMapper = diagnosisMapper;
        this.eventMapper = eventMapper;
        this.eventPublisher = eventPublisher;
        this.alertClient = alertClient;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    /**
     * 执行一次诊断（实时 / 回溯）
     */
    @Transactional
    public DiagnosisVO diagnose(DiagnoseRequest req) {
        String mode = req.getMode() == null ? "REALTIME" : req.getMode().toUpperCase();
        ParcelContext ctx = contextService.resolve(req.getParcelId(), req.getCropName(), req.getGrowthStage());
        LocalDateTime anchor = contextService.latestAnchor(req.getParcelId());

        LocalDateTime end;
        LocalDateTime start;
        if ("RETRO".equals(mode)) {
            end = parseTime(req.getWindowEnd(), anchor);
            start = parseTime(req.getWindowStart(), end.minusHours(24));
            if (start.isAfter(end)) {
                LocalDateTime tmp = start;
                start = end;
                end = tmp;
            }
            long hours = java.time.Duration.between(start, end).toHours();
            if (hours > properties.getRetroMaxHours()) {
                start = end.minusHours(properties.getRetroMaxHours());
            }
        } else {
            end = anchor;
            start = end.minusHours(Math.max(1, properties.getRealtimeLookbackHours()));
        }

        if (!Boolean.TRUE.equals(req.getForce())) {
            DiagnosisVO existed = findRecent(ctx.getParcelId(), mode, end);
            if (existed != null) {
                return existed;
            }
        }

        List<MetricSample> samples = contextService.series(ctx.getParcelId(), start, end);
        if (samples.isEmpty()) {
            return degrade(ctx, mode, start, end);
        }
        return run(ctx, mode, start, end, samples);
    }

    /**
     * MQ / 定时巡检触发的异步实时诊断
     */
    @Async("stressExecutor")
    public void diagnoseAsync(Long parcelId, String mode) {
        try {
            DiagnoseRequest req = new DiagnoseRequest();
            req.setParcelId(parcelId);
            req.setMode(mode);
            diagnose(req);
        } catch (Exception e) {
            log.error("异步胁迫诊断失败 parcelId={}, err={}", parcelId, e.getMessage());
        }
    }

    /**
     * 预胁迫推演：消费 agri-env-forecast 的未来环境序列，输出预胁迫窗口
     */
    @Transactional
    public PredictionVO predict(PredictRequest req) {
        ParcelContext ctx = contextService.resolve(req.getParcelId(), req.getCropName(), req.getGrowthStage());
        List<MetricSample> samples = new ArrayList<>();
        long seq = 0;
        for (PredictRequest.PredictPoint p : req.getPoints()) {
            if (p.getMetricCode() == null || p.getTime() == null || p.getValue() == null) {
                continue;
            }
            samples.add(new MetricSample(seq++, p.getMetricCode(), p.getTime(), p.getValue()));
        }
        PredictionVO vo = new PredictionVO();
        vo.setParcelId(req.getParcelId());
        vo.setCropName(ctx.getCropName());
        vo.setGrowthStage(ctx.getGrowthStage());
        if (samples.isEmpty()) {
            vo.setStressLevel("NONE");
            vo.setSummary("推演序列为空，未发现预胁迫窗口");
            vo.setDataQuality("NO_DATA");
            vo.setWindows(new ArrayList<>());
            return vo;
        }
        LocalDateTime start = samples.stream().map(MetricSample::getCollectTime).min(LocalDateTime::compareTo).orElse(null);
        LocalDateTime end = samples.stream().map(MetricSample::getCollectTime).max(LocalDateTime::compareTo).orElse(null);
        StressOutcome outcome = engine.evaluate(samples, toleranceCatalog.resolve(ctx.getCropName(), ctx.getGrowthStage()),
                ctx.getDevices(), ctx.isGreenhouse());

        StressDiagnosis d = persist(ctx, "PREDICT", start, end, outcome);
        vo.setStressLevel(outcome.getStressLevel());
        vo.setDominantType(outcome.getDominantType());
        vo.setAccumulatedMinutes(outcome.getAccumulatedMinutes());
        vo.setAccumulateIndex(outcome.getAccumulateIndex());
        vo.setRootCause(outcome.getRootCause());
        vo.setSummary(outcome.getSummary());
        vo.setDataQuality(outcome.getDataQuality());
        vo.setWindows(outcome.getEvents().stream().map(e -> {
            PredictionVO.Window w = new PredictionVO.Window();
            w.setStressType(e.getStressType());
            StressType t = StressType.of(e.getStressType());
            w.setStressTypeLabel(t == null ? e.getStressType() : t.getLabel());
            w.setStressLevel(e.getStressLevel());
            w.setStart(e.getStartedAt());
            w.setEnd(e.getEndedAt());
            w.setMinutes(e.getAccumulatedMinutes());
            w.setProbability(probabilityOf(e));
            w.setPeakValue(e.getPeakValue());
            w.setThresholdValue(e.getThresholdValue());
            return w;
        }).collect(Collectors.toList()));
        log.info("预胁迫推演完成 parcelId={}, diagnosisNo={}, level={}", req.getParcelId(), d.getDiagnosisNo(),
                outcome.getStressLevel());
        return vo;
    }

    /* ---------------- 内部实现 ---------------- */

    private DiagnosisVO run(ParcelContext ctx, String mode, LocalDateTime start, LocalDateTime end,
                            List<MetricSample> samples) {
        StressOutcome outcome = engine.evaluate(samples,
                toleranceCatalog.resolve(ctx.getCropName(), ctx.getGrowthStage()), ctx.getDevices(), ctx.isGreenhouse());
        if ("DEGRADED".equals(outcome.getDataQuality()) && properties.isDegradeToThreshold()) {
            log.warn("时序样本不足，回退传统阈值告警模式 parcelId={}", ctx.getParcelId());
        }
        StressDiagnosis d = persist(ctx, mode, start, end, outcome);
        List<StressPrescription> prescriptions = new ArrayList<>();
        if (!"NONE".equals(outcome.getStressLevel())) {
            prescriptions = prescriptionService.build(d, outcome.getEvents());
            pushAlert(ctx, d, outcome);
        }
        contextService.bindSnapshot(ctx.getParcelId(), d.getDiagnosisNo(), d.getStressLevel(), start, end,
                outcome.getMetricIdStart(), outcome.getMetricIdEnd(), outcome.getSampleCount());
        publish(d, outcome);
        List<StressEventRecord> events = eventMapper.selectList(new LambdaQueryWrapper<StressEventRecord>()
                .eq(StressEventRecord::getDiagnosisId, d.getId()));
        return StressAssembler.toVO(d, events, prescriptions);
    }

    private StressDiagnosis persist(ParcelContext ctx, String mode, LocalDateTime start, LocalDateTime end,
                                    StressOutcome outcome) {
        StressDiagnosis d = new StressDiagnosis();
        d.setDiagnosisNo("ST" + LocalDateTime.now().format(NO_FMT) + ctx.getParcelId());
        d.setParcelId(ctx.getParcelId());
        d.setCropName(ctx.getCropName());
        d.setGrowthStage(ctx.getGrowthStage());
        d.setMode(mode);
        d.setWindowStart(start);
        d.setWindowEnd(end);
        d.setStressLevel(outcome.getStressLevel());
        d.setDominantType(outcome.getDominantType());
        d.setAccumulatedMinutes(outcome.getAccumulatedMinutes());
        d.setAccumulateIndex(outcome.getAccumulateIndex());
        d.setInstantExceeded(outcome.isInstantExceeded() ? 1 : 0);
        d.setRootCause(outcome.getRootCause());
        d.setDataQuality(outcome.getDataQuality());
        d.setSummary(outcome.getSummary());
        d.setMetricIds(outcome.getMetricIdStart() == null ? null
                : outcome.getMetricIdStart() + "~" + outcome.getMetricIdEnd());
        d.setEvidenceJson(writeEvidence(ctx, outcome));
        d.setCreatedAt(LocalDateTime.now());
        diagnosisMapper.insert(d);

        for (StressEventResult e : outcome.getEvents()) {
            StressEventRecord record = new StressEventRecord();
            record.setDiagnosisId(d.getId());
            record.setStressType(e.getStressType());
            record.setStressLevel(e.getStressLevel());
            record.setAccumulatedMinutes(e.getAccumulatedMinutes());
            record.setPeakValue(e.getPeakValue());
            record.setThresholdValue(e.getThresholdValue());
            record.setExceedRatio(e.getExceedRatio());
            record.setRootCause(e.getRootCause());
            record.setStartedAt(e.getStartedAt());
            record.setEndedAt(e.getEndedAt());
            eventMapper.insert(record);
        }
        return d;
    }

    private DiagnosisVO degrade(ParcelContext ctx, String mode, LocalDateTime start, LocalDateTime end) {
        StressOutcome outcome = new StressOutcome();
        outcome.setStressLevel("NONE");
        outcome.setRootCause("UNKNOWN");
        outcome.setDataQuality("DEGRADED");
        outcome.setSummary(properties.isDegradeToThreshold()
                ? "时序数据不可用，已回退传统阈值告警模式；建议核查 agri-resource 与采集链路。"
                : "时序数据不可用，本次未形成诊断结论。");
        StressDiagnosis d = persist(ctx, mode, start, end, outcome);
        log.warn("胁迫诊断降级 parcelId={}, diagnosisNo={}", ctx.getParcelId(), d.getDiagnosisNo());
        return StressAssembler.toVO(d, new ArrayList<>(), new ArrayList<>());
    }

    private DiagnosisVO findRecent(Long parcelId, String mode, LocalDateTime end) {
        List<StressDiagnosis> list = diagnosisMapper.selectList(new LambdaQueryWrapper<StressDiagnosis>()
                .eq(StressDiagnosis::getParcelId, parcelId)
                .eq(StressDiagnosis::getMode, mode)
                .between(StressDiagnosis::getWindowEnd, end.minusMinutes(3), end.plusMinutes(3))
                .orderByDesc(StressDiagnosis::getId)
                .last("limit 1"));
        if (list.isEmpty()) {
            return null;
        }
        StressDiagnosis d = list.get(0);
        List<StressEventRecord> events = eventMapper.selectList(new LambdaQueryWrapper<StressEventRecord>()
                .eq(StressEventRecord::getDiagnosisId, d.getId()));
        return StressAssembler.toVO(d, events, prescriptionService.listByDiagnosis(d.getId()));
    }

    private void pushAlert(ParcelContext ctx, StressDiagnosis d, StressOutcome outcome) {
        if (StressLevel.of(outcome.getStressLevel()).getSeverity() < 2) {
            return;
        }
        StressType type = StressType.of(outcome.getDominantType());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("farmId", ctx.getParcelId());
        body.put("metric", type == null ? "环境胁迫" : type.getLabel());
        body.put("value", outcome.getAccumulateIndex());
        body.put("level", StressLevel.of(outcome.getStressLevel()) == StressLevel.HIGH ? 3 : 2);
        body.put("status", 0);
        body.put("content", "胁迫诊断告警：" + outcome.getSummary());
        try {
            alertClient.create(body);
        } catch (Exception e) {
            log.warn("胁迫告警推送降级 diagnosisNo={}, err={}", d.getDiagnosisNo(), e.getMessage());
        }
    }

    private void publish(StressDiagnosis d, StressOutcome outcome) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("diagnosisNo", d.getDiagnosisNo());
        payload.put("parcelId", d.getParcelId());
        payload.put("stressLevel", d.getStressLevel());
        payload.put("dominantType", d.getDominantType());
        payload.put("accumulatedMinutes", d.getAccumulatedMinutes());
        payload.put("rootCause", d.getRootCause());
        eventPublisher.publish(EventTypes.STRESS_DIAGNOSED, payload);
        if (StressLevel.of(d.getStressLevel()).getSeverity() >= 2) {
            eventPublisher.publish(EventTypes.STRESS_ALERTED, payload);
        }
    }

    private BigDecimal probabilityOf(StressEventResult e) {
        StressLevel level = StressLevel.of(e.getStressLevel());
        double base = level == StressLevel.HIGH ? 0.85 : level == StressLevel.MEDIUM ? 0.65 : 0.4;
        double boost = Math.min(0.1, e.getAccumulatedMinutes() / 6000.0);
        return BigDecimal.valueOf(Math.min(0.97, base + boost)).setScale(2, RoundingMode.HALF_UP);
    }

    private String writeEvidence(ParcelContext ctx, StressOutcome outcome) {
        Map<String, Object> evidence = new LinkedHashMap<>();
        evidence.put("crop", ctx.getCropName());
        evidence.put("growthStage", ctx.getGrowthStage());
        evidence.put("greenhouse", ctx.isGreenhouse());
        evidence.put("sampleCount", outcome.getSampleCount());
        evidence.put("droppedSamples", outcome.getDroppedSamples());
        evidence.put("devices", ctx.getDevices());
        evidence.put("events", outcome.getEvents());
        try {
            return objectMapper.writeValueAsString(evidence);
        } catch (Exception e) {
            return null;
        }
    }

    private LocalDateTime parseTime(String value, LocalDateTime fallback) {
        if (value == null || value.trim().isEmpty()) {
            return fallback;
        }
        try {
            return LocalDateTime.parse(value.trim().replace(' ', 'T'));
        } catch (Exception e) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "时间格式错误，应为 yyyy-MM-dd HH:mm:ss：" + value);
        }
    }
}
