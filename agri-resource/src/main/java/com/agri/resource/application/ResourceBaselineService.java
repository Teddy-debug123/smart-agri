package com.agri.resource.application;

import com.agri.common.util.UserContext;
import com.agri.contracts.common.ErrorCode;
import com.agri.contracts.dto.MetricStatDTO;
import com.agri.contracts.dto.ParcelBaselineDTO;
import com.agri.contracts.exception.ApiException;
import com.agri.resource.application.assembler.ResourceAssembler;
import com.agri.resource.domain.model.EnvMetric;
import com.agri.resource.domain.model.LandParcel;
import com.agri.resource.domain.model.SoilProfile;
import com.agri.resource.domain.model.WeatherObservation;
import com.agri.resource.domain.repository.EnvMetricRepository;
import com.agri.resource.domain.repository.LandParcelRepository;
import com.agri.resource.infrastructure.persistence.mapper.SoilProfileMapper;
import com.agri.resource.infrastructure.persistence.mapper.WeatherObservationMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 资源基线查询服务：聚合地块 + 土壤 + 气象 + 环境指标统计，供适宜性评估拉取
 */
@Service
public class ResourceBaselineService {

    private final LandParcelRepository parcelRepository;
    private final SoilProfileMapper soilMapper;
    private final WeatherObservationMapper weatherMapper;
    private final EnvMetricRepository envMetricRepository;
    private final ResourceSnapshotService snapshotService;

    public ResourceBaselineService(LandParcelRepository parcelRepository, SoilProfileMapper soilMapper,
                                   WeatherObservationMapper weatherMapper, EnvMetricRepository envMetricRepository,
                                   ResourceSnapshotService snapshotService) {
        this.parcelRepository = parcelRepository;
        this.soilMapper = soilMapper;
        this.weatherMapper = weatherMapper;
        this.envMetricRepository = envMetricRepository;
        this.snapshotService = snapshotService;
    }

    /**
     * 构建基线（纯读，不写快照）
     */
    public ParcelBaselineDTO buildBaseline(Long parcelId) {
        LandParcel parcel = parcelRepository.findById(parcelId);
        if (parcel == null) {
            throw new ApiException(ErrorCode.NOT_FOUND, "地块不存在：" + parcelId);
        }
        SoilProfile soil = latestSoil(parcelId);
        WeatherObservation weather = latestWeather(parcelId);
        Map<String, MetricStatDTO> envStats = buildEnvStats(parcelId);

        ParcelBaselineDTO baseline = new ParcelBaselineDTO();
        baseline.setParcel(ResourceAssembler.toParcelDTO(parcel));
        baseline.setSoilProfile(ResourceAssembler.toSoilDTO(soil));
        baseline.setWeatherLatest(ResourceAssembler.toWeatherDTO(weather));
        baseline.setEnvStats(envStats);
        return baseline;
    }

    /**
     * 获取基线并固化快照（供评估服务拉取，保证评估可溯源）
     */
    public ParcelBaselineDTO getBaselineWithSnapshot(Long parcelId) {
        ParcelBaselineDTO baseline = buildBaseline(parcelId);
        snapshotService.createSnapshot(baseline, "BASELINE_FETCH", UserContext.getUsername());
        return baseline;
    }

    public Map<String, MetricStatDTO> buildEnvStats(Long parcelId) {
        List<MetricStatDTO> stats = envMetricRepository.selectMetricStats(parcelId);
        List<EnvMetric> latestList = envMetricRepository.selectLatestByParcel(parcelId);
        Map<String, BigDecimal> latestMap = new LinkedHashMap<>();
        for (EnvMetric m : latestList) {
            latestMap.put(m.getMetricCode(), m.getValue());
        }
        Map<String, MetricStatDTO> envStats = new LinkedHashMap<>();
        for (MetricStatDTO stat : stats) {
            stat.setLatestValue(latestMap.get(stat.getMetricCode()));
            envStats.put(stat.getMetricCode(), stat);
        }
        return envStats;
    }

    private SoilProfile latestSoil(Long parcelId) {
        List<SoilProfile> list = soilMapper.selectList(new LambdaQueryWrapper<SoilProfile>()
                .eq(SoilProfile::getParcelId, parcelId)
                .orderByDesc(SoilProfile::getSamplingTime)
                .orderByDesc(SoilProfile::getId)
                .last("limit 1"));
        return list.isEmpty() ? null : list.get(0);
    }

    private WeatherObservation latestWeather(Long parcelId) {
        List<WeatherObservation> list = weatherMapper.selectList(new LambdaQueryWrapper<WeatherObservation>()
                .eq(WeatherObservation::getParcelId, parcelId)
                .orderByDesc(WeatherObservation::getCollectTime)
                .orderByDesc(WeatherObservation::getId)
                .last("limit 1"));
        return list.isEmpty() ? null : list.get(0);
    }
}
