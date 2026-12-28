package com.agri.stress.application;

import com.agri.contracts.common.ErrorCode;
import com.agri.contracts.common.PageQuery;
import com.agri.contracts.common.PageResult;
import com.agri.stress.domain.model.StressDiagnosis;
import com.agri.stress.domain.model.StressEventRecord;
import com.agri.stress.domain.model.StressPrescription;
import com.agri.stress.domain.model.StressType;
import com.agri.stress.domain.service.MetricSample;
import com.agri.stress.domain.service.ResolvedTolerance;
import com.agri.stress.domain.service.ToleranceCatalog;
import com.agri.stress.infrastructure.persistence.mapper.StressDiagnosisMapper;
import com.agri.stress.infrastructure.persistence.mapper.StressEventMapper;
import com.agri.stress.infrastructure.persistence.mapper.StressPrescriptionMapper;
import com.agri.stress.interfaces.dto.DiagnosisVO;
import com.agri.stress.interfaces.dto.TimelineVO;
import com.agri.contracts.exception.ApiException;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 胁迫诊断查询服务（读侧，CQRS 读模型）
 */
@Service
public class StressQueryService {

    private static final Map<String, String> SORT_WHITELIST = new LinkedHashMap<>();
    private static final List<String> METRIC_ORDER = java.util.Arrays.asList("TEMP", "HUMIDITY", "SOIL_MOISTURE", "LIGHT");
    private static final Map<String, String> METRIC_NAME = new LinkedHashMap<>();
    private static final Map<String, String> METRIC_UNIT = new LinkedHashMap<>();

    static {
        SORT_WHITELIST.put("id", "id");
        SORT_WHITELIST.put("windowEnd", "window_end");
        SORT_WHITELIST.put("accumulateIndex", "accumulate_index");
        SORT_WHITELIST.put("createdAt", "created_at");
        METRIC_NAME.put("TEMP", "空气温度");
        METRIC_NAME.put("HUMIDITY", "空气湿度");
        METRIC_NAME.put("SOIL_MOISTURE", "土壤湿度");
        METRIC_NAME.put("LIGHT", "光照强度");
        METRIC_UNIT.put("TEMP", "℃");
        METRIC_UNIT.put("HUMIDITY", "%");
        METRIC_UNIT.put("SOIL_MOISTURE", "%");
        METRIC_UNIT.put("LIGHT", "lux");
    }

    private final StressDiagnosisMapper diagnosisMapper;
    private final StressEventMapper eventMapper;
    private final StressPrescriptionMapper prescriptionMapper;
    private final StressContextService contextService;
    private final ToleranceCatalog toleranceCatalog;
    private final StressPrescriptionService prescriptionService;

    public StressQueryService(StressDiagnosisMapper diagnosisMapper, StressEventMapper eventMapper,
                              StressPrescriptionMapper prescriptionMapper, StressContextService contextService,
                              ToleranceCatalog toleranceCatalog, StressPrescriptionService prescriptionService) {
        this.diagnosisMapper = diagnosisMapper;
        this.eventMapper = eventMapper;
        this.prescriptionMapper = prescriptionMapper;
        this.contextService = contextService;
        this.toleranceCatalog = toleranceCatalog;
        this.prescriptionService = prescriptionService;
    }

    public PageResult<DiagnosisVO> page(PageQuery query, Long parcelId, String stressLevel) {
        int pageNo = query.safePage();
        int pageSize = query.safeSize();
        String sort = query.resolveSort(SORT_WHITELIST, "id,desc");
        LambdaQueryWrapper<StressDiagnosis> wrapper = new LambdaQueryWrapper<StressDiagnosis>()
                .eq(parcelId != null, StressDiagnosis::getParcelId, parcelId)
                .ne(StressDiagnosis::getMode, "PREDICT")
                .eq(stressLevel != null && !stressLevel.isEmpty(), StressDiagnosis::getStressLevel, stressLevel)
                .last("ORDER BY " + sort);
        Page<StressDiagnosis> result = diagnosisMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        List<DiagnosisVO> records = result.getRecords().stream()
                .map(d -> StressAssembler.toVO(d, eventsOf(d.getId()), prescriptionService.listByDiagnosis(d.getId())))
                .collect(Collectors.toList());
        return PageResult.of(records, result.getTotal(), pageNo, pageSize, sort);
    }

    public DiagnosisVO detail(Long id) {
        StressDiagnosis d = diagnosisMapper.selectById(id);
        if (d == null) {
            throw new ApiException(ErrorCode.NOT_FOUND, "诊断记录不存在：" + id);
        }
        return StressAssembler.toVO(d, eventsOf(id), prescriptionService.listByDiagnosis(id));
    }

    public DiagnosisVO latest(Long parcelId) {
        List<StressDiagnosis> list = diagnosisMapper.selectList(new LambdaQueryWrapper<StressDiagnosis>()
                .eq(StressDiagnosis::getParcelId, parcelId)
                .eq(StressDiagnosis::getMode, "REALTIME")
                .orderByDesc(StressDiagnosis::getId)
                .last("limit 1"));
        return list.isEmpty() ? null : StressAssembler.toVO(list.get(0), eventsOf(list.get(0).getId()),
                prescriptionService.listByDiagnosis(list.get(0).getId()));
    }

    public List<DiagnosisVO.PrescriptionVO> prescriptions(Long parcelId) {
        return prescriptionService.listByParcel(parcelId).stream()
                .map(StressAssembler::toPrescription).collect(Collectors.toList());
    }

    /**
     * 时序画布：最新采集时刻锚点 + 回溯窗口多通道曲线 + 胁迫色带 + 生效阈值
     */
    public TimelineVO timeline(Long parcelId, int hours) {
        int span = Math.max(1, Math.min(hours, 168));
        LocalDateTime anchor = contextService.latestAnchor(parcelId);
        LocalDateTime start = anchor.minusHours(span);
        ParcelContext ctx = contextService.resolve(parcelId, null, null);
        ResolvedTolerance tolerance = toleranceCatalog.resolve(ctx.getCropName(), ctx.getGrowthStage());
        List<MetricSample> samples = contextService.series(parcelId, start, anchor.plusMinutes(1));

        TimelineVO vo = new TimelineVO();
        vo.setParcelId(parcelId);
        vo.setCropName(ctx.getCropName());
        vo.setGrowthStage(ctx.getGrowthStage());
        vo.setAnchor(anchor);
        vo.setWindowStart(start);
        vo.setWindowEnd(anchor);
        Map<String, Double> thresholds = new LinkedHashMap<>();
        for (StressType type : StressType.values()) {
            thresholds.put(type.name(), tolerance.threshold(type.name()));
        }
        vo.setThresholds(thresholds);

        Map<String, List<MetricSample>> grouped = new LinkedHashMap<>();
        for (MetricSample s : samples) {
            grouped.computeIfAbsent(s.getMetricCode(), k -> new ArrayList<>()).add(s);
        }
        List<TimelineVO.Channel> channels = new ArrayList<>();
        for (String code : METRIC_ORDER) {
            List<MetricSample> series = grouped.get(code);
            if (series == null || series.isEmpty()) {
                continue;
            }
            TimelineVO.Channel channel = new TimelineVO.Channel();
            channel.setMetricCode(code);
            channel.setMetricName(METRIC_NAME.getOrDefault(code, code));
            channel.setUnit(METRIC_UNIT.getOrDefault(code, ""));
            channel.setPoints(series.stream()
                    .map(s -> new TimelineVO.Point(s.getCollectTime(), s.getValue().doubleValue(), s.getMetricId()))
                    .collect(Collectors.toList()));
            channels.add(channel);
        }
        vo.setChannels(channels);

        DiagnosisVO latest = latest(parcelId);
        vo.setLatest(latest);
        List<TimelineVO.Band> bands = new ArrayList<>();
        if (latest != null && latest.getEvents() != null) {
            for (DiagnosisVO.EventVO e : latest.getEvents()) {
                if (e.getStartedAt() == null || e.getEndedAt() == null) {
                    continue;
                }
                TimelineVO.Band band = new TimelineVO.Band();
                band.setStressType(e.getStressType());
                band.setStressLevel(e.getStressLevel());
                band.setStart(e.getStartedAt());
                band.setEnd(e.getEndedAt());
                bands.add(band);
            }
        }
        vo.setBands(bands);
        return vo;
    }

    /**
     * 统计概览：等级分布、类型分布、均累积指数、待下发处方
     */
    public Map<String, Object> overview() {
        List<StressDiagnosis> recent = diagnosisMapper.selectList(new LambdaQueryWrapper<StressDiagnosis>()
                .orderByDesc(StressDiagnosis::getId).last("limit 200"));
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("total", recent.size());
        map.put("levelCount", recent.stream().collect(Collectors.groupingBy(
                d -> d.getStressLevel() == null ? "NONE" : d.getStressLevel(), Collectors.counting())));
        map.put("typeCount", recent.stream()
                .filter(d -> d.getDominantType() != null)
                .collect(Collectors.groupingBy(StressDiagnosis::getDominantType, Collectors.counting())));
        map.put("avgIndex", recent.isEmpty() ? 0 : recent.stream()
                .filter(d -> d.getAccumulateIndex() != null)
                .mapToDouble(d -> d.getAccumulateIndex().doubleValue()).average().orElse(0));
        map.put("pendingPrescriptions", prescriptionMapper.selectCount(new LambdaQueryWrapper<StressPrescription>()
                .eq(StressPrescription::getStatus, "PENDING")));
        map.put("tolerance", toleranceCatalog.describe());
        return map;
    }

    private List<StressEventRecord> eventsOf(Long diagnosisId) {
        return eventMapper.selectList(new LambdaQueryWrapper<StressEventRecord>()
                .eq(StressEventRecord::getDiagnosisId, diagnosisId));
    }

    public List<StressPrescription> rawPrescriptions(Long parcelId) {
        return prescriptionService.listByParcel(parcelId);
    }
}
