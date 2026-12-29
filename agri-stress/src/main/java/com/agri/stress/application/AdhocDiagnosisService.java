package com.agri.stress.application;

import com.agri.contracts.common.ErrorCode;
import com.agri.contracts.exception.ApiException;
import com.agri.stress.domain.service.AccumulatedStressEngine;
import com.agri.stress.domain.service.DeviceSnapshot;
import com.agri.stress.domain.service.MetricSample;
import com.agri.stress.domain.service.ResolvedTolerance;
import com.agri.stress.domain.service.StressOutcome;
import com.agri.stress.domain.service.ToleranceCatalog;
import com.agri.stress.infrastructure.config.StressToleranceProperties;
import com.agri.stress.interfaces.dto.AdhocDiagnoseRequest;
import com.agri.stress.interfaces.dto.AdhocDiagnosisVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 沙盒诊断服务：把用户自定义的数值序列直接喂给累积胁迫模型，全程只读计算，不落库、不依赖真实设备；
 * 耐受参数复用 {@link ToleranceCatalog} 解析（作物 + 生育期），请求里的 tolerance 覆盖优先级更高。
 */
@Slf4j
@Service
public class AdhocDiagnosisService {

    /** 沙盒允许的指标编码，其余编码视为脏数据丢弃 */
    private static final Set<String> METRICS = new HashSet<>(
            Arrays.asList("TEMP", "HUMIDITY", "SOIL_MOISTURE", "LIGHT"));
    /** 沙盒诊断最少有效样本数 */
    private static final int MIN_SAMPLES = 2;

    private final AccumulatedStressEngine engine;
    private final ToleranceCatalog toleranceCatalog;

    public AdhocDiagnosisService(AccumulatedStressEngine engine, ToleranceCatalog toleranceCatalog) {
        this.engine = engine;
        this.toleranceCatalog = toleranceCatalog;
    }

    /**
     * 执行一次沙盒诊断
     */
    public AdhocDiagnosisVO diagnose(AdhocDiagnoseRequest req) {
        List<MetricSample> samples = new ArrayList<>();
        long seq = 1;
        for (AdhocDiagnoseRequest.Sample s : nullToEmpty(req.getSamples())) {
            if (s == null || s.getMetricCode() == null || s.getValue() == null) {
                continue;
            }
            String code = s.getMetricCode().trim().toUpperCase();
            if (!METRICS.contains(code)) {
                continue;
            }
            samples.add(new MetricSample(seq++, code, parseTime(s.getTime()), s.getValue()));
        }
        if (samples.size() < MIN_SAMPLES) {
            throw new ApiException(ErrorCode.BAD_REQUEST,
                    "样本不足：沙盒诊断至少需要 " + MIN_SAMPLES + " 条有效样本（当前 " + samples.size() + " 条）");
        }

        boolean greenhouse = req.getGreenhouse() == null || req.getGreenhouse();
        ResolvedTolerance tolerance = resolve(req.getCropName(), req.getGrowthStage(), req.getTolerance());
        // 沙盒没有真实设备快照，传入空对象：根因判定以自然天气驱动为主
        StressOutcome outcome = engine.evaluate(samples, tolerance, new DeviceSnapshot(), greenhouse);

        AdhocDiagnosisVO vo = new AdhocDiagnosisVO();
        fill(vo, outcome);
        vo.setCropName(req.getCropName());
        vo.setGrowthStage(req.getGrowthStage());
        vo.setGreenhouse(greenhouse);
        log.info("沙盒诊断完成 crop={}, stage={}, samples={}, level={}", req.getCropName(), req.getGrowthStage(),
                samples.size(), outcome.getStressLevel());
        return vo;
    }

    /**
     * 阈值解析：先按作物 + 生育期取耐受参数目录结果，再用请求里的 tolerance 逐项覆盖
     */
    private ResolvedTolerance resolve(String cropName, String growthStage, AdhocDiagnoseRequest.Tolerance override) {
        ResolvedTolerance base = toleranceCatalog.resolve(cropName, growthStage);
        if (override == null) {
            return base;
        }
        StressToleranceProperties.ToleranceProfile profile = new StressToleranceProperties.ToleranceProfile();
        profile.setCrop(base.crop());
        profile.setStage(base.stage());
        profile.setHeatHigh(base.threshold("HEAT"));
        profile.setHeatWarnMinutes(base.warnMinutes("HEAT"));
        profile.setHeatSevereMinutes(base.severeMinutes("HEAT"));
        profile.setDroughtLow(base.threshold("DROUGHT"));
        profile.setDroughtWarnMinutes(base.warnMinutes("DROUGHT"));
        profile.setDroughtSevereMinutes(base.severeMinutes("DROUGHT"));
        profile.setHighLight(base.threshold("HIGH_LIGHT"));
        profile.setHighLightWarnMinutes(base.warnMinutes("HIGH_LIGHT"));
        profile.setHighLightSevereMinutes(base.severeMinutes("HIGH_LIGHT"));
        profile.setLowLight(base.threshold("LOW_LIGHT"));
        profile.setLowLightWarnMinutes(base.warnMinutes("LOW_LIGHT"));
        profile.setLowLightSevereMinutes(base.severeMinutes("LOW_LIGHT"));
        profile.setHumidHigh(base.threshold("HUMID_STUFFY"));
        profile.setHumidWarnMinutes(base.warnMinutes("HUMID_STUFFY"));
        profile.setHumidSevereMinutes(base.severeMinutes("HUMID_STUFFY"));
        // 请求覆盖项优先级最高；tempLow 当前未建模低温胁迫，仅保留字段兼容
        if (override.getTempHigh() != null) {
            profile.setHeatHigh(override.getTempHigh());
        }
        if (override.getHumidityHigh() != null) {
            profile.setHumidHigh(override.getHumidityHigh());
        }
        if (override.getSoilLow() != null) {
            profile.setDroughtLow(override.getSoilLow());
        }
        if (override.getLightHigh() != null) {
            profile.setHighLight(override.getLightHigh());
        }
        if (override.getLightLow() != null) {
            profile.setLowLight(override.getLightLow());
        }
        return new ResolvedTolerance(profile);
    }

    private void fill(AdhocDiagnosisVO vo, StressOutcome outcome) {
        vo.setStressLevel(outcome.getStressLevel());
        vo.setDominantType(outcome.getDominantType());
        vo.setAccumulatedMinutes(outcome.getAccumulatedMinutes());
        vo.setAccumulateIndex(outcome.getAccumulateIndex() == null ? BigDecimal.ZERO : outcome.getAccumulateIndex());
        vo.setInstantExceeded(outcome.isInstantExceeded());
        vo.setRootCause(outcome.getRootCause());
        vo.setDataQuality(outcome.getDataQuality());
        vo.setSummary(outcome.getSummary());
        vo.setMetricIdStart(outcome.getMetricIdStart());
        vo.setMetricIdEnd(outcome.getMetricIdEnd());
        vo.setSampleCount(outcome.getSampleCount());
        vo.setDroppedSamples(outcome.getDroppedSamples());
        vo.setEvents(outcome.getEvents());
    }

    /** 时间解析：兼容 yyyy-MM-dd HH:mm:ss / yyyy-MM-ddTHH:mm:ss / yyyy-MM-dd HH:mm */
    private LocalDateTime parseTime(String text) {
        if (text == null || text.trim().isEmpty()) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "样本缺少采集时间");
        }
        String v = text.trim().replace(' ', 'T');
        if (v.length() == 16) {
            v = v + ":00";
        }
        try {
            return LocalDateTime.parse(v);
        } catch (Exception e) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "时间格式错误，应为 yyyy-MM-dd HH:mm:ss：" + text);
        }
    }

    private List<AdhocDiagnoseRequest.Sample> nullToEmpty(List<AdhocDiagnoseRequest.Sample> list) {
        return list == null ? Collections.<AdhocDiagnoseRequest.Sample>emptyList() : list;
    }
}
