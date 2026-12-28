package com.agri.stress.application;

import com.agri.common.result.R;
import com.agri.contracts.common.ApiResponse;
import com.agri.contracts.common.PageResult;
import com.agri.contracts.dto.EnvMetricDTO;
import com.agri.stress.domain.service.DeviceSnapshot;
import com.agri.stress.domain.service.MetricSample;
import com.agri.stress.infrastructure.client.DeviceClient;
import com.agri.stress.infrastructure.client.FarmClient;
import com.agri.stress.infrastructure.client.ResourceSeriesClient;
import com.agri.stress.infrastructure.client.dto.BatchInfo;
import com.agri.stress.infrastructure.client.dto.DeviceInfo;
import com.agri.stress.infrastructure.client.dto.FarmInfo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 跨服务上下文聚合：agri-farm 作物/生育期、agri-device 执行器、agri-resource 时序
 */
@Slf4j
@Service
public class StressContextService {

    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final ResourceSeriesClient resourceClient;
    private final FarmClient farmClient;
    private final DeviceClient deviceClient;

    public StressContextService(ResourceSeriesClient resourceClient, FarmClient farmClient, DeviceClient deviceClient) {
        this.resourceClient = resourceClient;
        this.farmClient = farmClient;
        this.deviceClient = deviceClient;
    }

    /**
     * 解析地块上下文；上游不可用时使用保守默认值，保证诊断可降级运行
     */
    public ParcelContext resolve(Long parcelId, String cropOverride, String stageOverride) {
        ParcelContext ctx = new ParcelContext();
        ctx.setParcelId(parcelId);
        String crop = cropOverride;
        String stage = stageOverride;
        try {
            R<FarmInfo> resp = farmClient.get(parcelId);
            FarmInfo farm = resp == null ? null : resp.getData();
            if (farm != null) {
                if (crop == null || crop.isEmpty()) {
                    crop = farm.getCropType();
                }
                ctx.setGreenhouse(farm.getFarmType() != null && farm.getFarmType() == 2);
                ctx.setOwnerUserId(farm.getUserId());
            }
            if (stage == null || stage.isEmpty()) {
                stage = inferStage(parcelId);
            }
        } catch (Exception e) {
            log.warn("地块上下文降级 parcelId={}, err={}", parcelId, e.getMessage());
        }
        ctx.setCropName(crop == null || crop.isEmpty() ? "通用" : crop);
        ctx.setGrowthStage(stage == null || stage.isEmpty() ? "DEFAULT" : stage);
        ctx.setDevices(loadDevices(parcelId));
        return ctx;
    }

    /**
     * 依据最近一次种植批次推断生育期
     */
    private String inferStage(Long parcelId) {
        try {
            R<List<BatchInfo>> resp = farmClient.batches(parcelId);
            List<BatchInfo> batches = resp == null ? null : resp.getData();
            if (batches == null || batches.isEmpty()) {
                return "DEFAULT";
            }
            BatchInfo latest = batches.stream()
                    .filter(b -> b.getStatus() == null || b.getStatus() == 1)
                    .findFirst().orElse(batches.get(0));
            if (latest.getPlantDate() == null) {
                return "DEFAULT";
            }
            long days = Duration.between(latest.getPlantDate().atStartOfDay(), LocalDate.now().atStartOfDay()).toDays();
            if (days < 20) {
                return "苗期";
            }
            if (days < 55) {
                return "生长期";
            }
            return "结果期";
        } catch (Exception e) {
            return "DEFAULT";
        }
    }

    private DeviceSnapshot loadDevices(Long farmId) {
        DeviceSnapshot snapshot = new DeviceSnapshot();
        try {
            R<List<DeviceInfo>> resp = deviceClient.list(farmId);
            List<DeviceInfo> list = resp == null ? null : resp.getData();
            if (list == null) {
                return snapshot;
            }
            for (DeviceInfo d : list) {
                String type = d.getType() == null ? "" : d.getType().toUpperCase();
                boolean online = d.getStatus() != null && d.getStatus() == 1;
                snapshot.getTypes().add(type);
                if (type.contains("IRRIG") || type.contains("WATER")) {
                    snapshot.setIrrigationPresent(true);
                    snapshot.setIrrigationOnline(snapshot.isIrrigationOnline() || online);
                } else if (type.contains("FAN") || type.contains("VENT")) {
                    snapshot.setFanPresent(true);
                    snapshot.setFanOnline(snapshot.isFanOnline() || online);
                } else if (type.contains("SHADE") || type.contains("CURTAIN")) {
                    snapshot.setShadePresent(true);
                    snapshot.setShadeOnline(snapshot.isShadeOnline() || online);
                }
            }
        } catch (Exception e) {
            log.warn("执行器状态降级 farmId={}, err={}", farmId, e.getMessage());
        }
        return snapshot;
    }

    /**
     * 拉取时间窗口内的多通道时序
     */
    public List<MetricSample> series(Long parcelId, LocalDateTime start, LocalDateTime end) {
        List<MetricSample> list = new ArrayList<>();
        try {
            ApiResponse<PageResult<EnvMetricDTO>> resp = resourceClient.page(parcelId,
                    start.format(TS), end.format(TS), 1, 500, "collectTime,asc");
            if (resp == null || resp.getData() == null || resp.getData().getRecords() == null) {
                return list;
            }
            for (EnvMetricDTO dto : resp.getData().getRecords()) {
                if (dto.getMetricCode() == null || dto.getCollectTime() == null || dto.getValue() == null) {
                    continue;
                }
                list.add(new MetricSample(dto.getId(), dto.getMetricCode(), dto.getCollectTime(), dto.getValue()));
            }
        } catch (Exception e) {
            log.warn("时序拉取失败 parcelId={}, err={}", parcelId, e.getMessage());
        }
        return list;
    }

    /**
     * 最新采集时刻：作为实时诊断窗口与预报起点的锚点
     */
    public LocalDateTime latestAnchor(Long parcelId) {
        try {
            ApiResponse<List<EnvMetricDTO>> resp = resourceClient.latest(parcelId);
            if (resp != null && resp.getData() != null) {
                return resp.getData().stream()
                        .map(EnvMetricDTO::getCollectTime)
                        .filter(t -> t != null)
                        .max(LocalDateTime::compareTo)
                        .orElse(LocalDateTime.now());
            }
        } catch (Exception e) {
            log.warn("最新采集时刻拉取失败 parcelId={}, err={}", parcelId, e.getMessage());
        }
        return LocalDateTime.now();
    }

    /**
     * 胁迫事件快照回写 agri-resource，绑定原始时序主键区间
     */
    public void bindSnapshot(Long parcelId, String diagnosisNo, String level, LocalDateTime start,
                             LocalDateTime end, Long idStart, Long idEnd, int sampleCount) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("diagnosisNo", diagnosisNo);
        body.put("stressLevel", level);
        body.put("windowStart", start == null ? null : start.format(TS));
        body.put("windowEnd", end == null ? null : end.format(TS));
        body.put("metricIdStart", idStart);
        body.put("metricIdEnd", idEnd);
        body.put("sampleCount", sampleCount);
        try {
            resourceClient.bindStress(parcelId, body);
        } catch (Exception e) {
            log.warn("胁迫快照回写降级 parcelId={}, err={}", parcelId, e.getMessage());
        }
    }
}
