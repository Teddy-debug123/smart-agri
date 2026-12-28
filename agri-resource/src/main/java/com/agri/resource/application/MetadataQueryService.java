package com.agri.resource.application;

import com.agri.contracts.common.ErrorCode;
import com.agri.contracts.common.PageQuery;
import com.agri.contracts.common.PageResult;
import com.agri.contracts.dto.MetricDefinitionDTO;
import com.agri.contracts.dto.SoilProfileDTO;
import com.agri.contracts.dto.WeatherObservationDTO;
import com.agri.contracts.exception.ApiException;
import com.agri.resource.application.assembler.ResourceAssembler;
import com.agri.resource.domain.model.SoilProfile;
import com.agri.resource.domain.model.WeatherObservation;
import com.agri.resource.infrastructure.persistence.mapper.SoilProfileMapper;
import com.agri.resource.infrastructure.persistence.mapper.WeatherObservationMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 土壤/气象/指标元数据查询服务（读侧）
 */
@Service
public class MetadataQueryService {

    private static final Map<String, String> SOIL_SORT = new LinkedHashMap<>();
    private static final Map<String, String> WEATHER_SORT = new LinkedHashMap<>();

    static {
        SOIL_SORT.put("id", "id");
        SOIL_SORT.put("samplingTime", "sampling_time");
        SOIL_SORT.put("createTime", "create_time");
        SOIL_SORT.put("ph", "ph");
        WEATHER_SORT.put("id", "id");
        WEATHER_SORT.put("collectTime", "collect_time");
        WEATHER_SORT.put("temperature", "temperature");
        WEATHER_SORT.put("humidity", "humidity");
    }

    private final SoilProfileMapper soilMapper;
    private final WeatherObservationMapper weatherMapper;
    private final MetricDefinitionService metricDefinitionService;

    public MetadataQueryService(SoilProfileMapper soilMapper, WeatherObservationMapper weatherMapper,
                                MetricDefinitionService metricDefinitionService) {
        this.soilMapper = soilMapper;
        this.weatherMapper = weatherMapper;
        this.metricDefinitionService = metricDefinitionService;
    }

    public PageResult<SoilProfileDTO> pageSoil(Long parcelId, PageQuery query) {
        int pageNo = query.safePage();
        int pageSize = query.safeSize();
        String sort = query.resolveSort(SOIL_SORT, "samplingTime,desc");
        LambdaQueryWrapper<SoilProfile> wrapper = new LambdaQueryWrapper<SoilProfile>()
                .eq(parcelId != null, SoilProfile::getParcelId, parcelId)
                .last("ORDER BY " + sort);
        Page<SoilProfile> result = soilMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        List<SoilProfileDTO> records = result.getRecords().stream()
                .map(ResourceAssembler::toSoilDTO).collect(Collectors.toList());
        return PageResult.of(records, result.getTotal(), pageNo, pageSize, sort);
    }

    public SoilProfileDTO getSoil(Long id) {
        SoilProfile soil = soilMapper.selectById(id);
        if (soil == null) {
            throw new ApiException(ErrorCode.NOT_FOUND, "土壤记录不存在：" + id);
        }
        return ResourceAssembler.toSoilDTO(soil);
    }

    public PageResult<WeatherObservationDTO> pageWeather(Long parcelId, PageQuery query) {
        int pageNo = query.safePage();
        int pageSize = query.safeSize();
        String sort = query.resolveSort(WEATHER_SORT, "collectTime,desc");
        LambdaQueryWrapper<WeatherObservation> wrapper = new LambdaQueryWrapper<WeatherObservation>()
                .eq(parcelId != null, WeatherObservation::getParcelId, parcelId)
                .last("ORDER BY " + sort);
        Page<WeatherObservation> result = weatherMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        List<WeatherObservationDTO> records = result.getRecords().stream()
                .map(ResourceAssembler::toWeatherDTO).collect(Collectors.toList());
        return PageResult.of(records, result.getTotal(), pageNo, pageSize, sort);
    }

    public List<MetricDefinitionDTO> listMetricDefinitions() {
        return metricDefinitionService.listAll();
    }
}
