package com.agri.resource.application;

import cn.hutool.core.util.StrUtil;
import com.agri.common.util.UserContext;
import com.agri.contracts.common.ErrorCode;
import com.agri.contracts.dto.WeatherObservationDTO;
import com.agri.contracts.event.EventTypes;
import com.agri.contracts.event.ParcelUpdatedPayload;
import com.agri.contracts.exception.ApiException;
import com.agri.resource.application.assembler.ResourceAssembler;
import com.agri.resource.domain.model.LandParcel;
import com.agri.resource.domain.model.WeatherObservation;
import com.agri.resource.domain.repository.LandParcelRepository;
import com.agri.resource.infrastructure.audit.AuditLog;
import com.agri.resource.infrastructure.mq.OutboxService;
import com.agri.resource.infrastructure.persistence.mapper.WeatherObservationMapper;
import com.agri.resource.interfaces.dto.WeatherObservationRequest;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 气象环境基础元数据命令服务
 */
@Service
public class WeatherCommandService {

    private final WeatherObservationMapper weatherMapper;
    private final LandParcelRepository parcelRepository;
    private final OutboxService outboxService;

    public WeatherCommandService(WeatherObservationMapper weatherMapper, LandParcelRepository parcelRepository,
                                 OutboxService outboxService) {
        this.weatherMapper = weatherMapper;
        this.parcelRepository = parcelRepository;
        this.outboxService = outboxService;
    }

    @Transactional(rollbackFor = Exception.class)
    @AuditLog(module = "resource", action = "weather_create")
    public WeatherObservationDTO create(WeatherObservationRequest req) {
        LandParcel parcel = parcelRepository.findById(req.getParcelId());
        if (parcel == null) {
            throw new ApiException(ErrorCode.NOT_FOUND, "地块不存在：" + req.getParcelId());
        }
        WeatherObservation weather = new WeatherObservation();
        weather.setParcelId(req.getParcelId());
        weather.setTemperature(req.getTemperature());
        weather.setHumidity(req.getHumidity());
        weather.setRainfall(req.getRainfall());
        weather.setLightIntensity(req.getLightIntensity());
        weather.setWindSpeed(req.getWindSpeed());
        weather.setCo2(req.getCo2());
        weather.setCollectTime(req.getCollectTime() == null ? LocalDateTime.now() : req.getCollectTime());
        weather.setVersion(1);
        weather.setSource("MANUAL");
        weather.setTraceId(MDC.get("traceId"));
        weather.setCreatedBy(StrUtil.blankToDefault(UserContext.getUsername(), "system"));
        weather.setCreateTime(LocalDateTime.now());
        weatherMapper.insert(weather);

        ParcelUpdatedPayload payload = new ParcelUpdatedPayload();
        payload.setParcelId(parcel.getId());
        payload.setParcelNo(parcel.getParcelNo());
        payload.setChangeType("WEATHER_UPDATE");
        payload.setVersion(parcel.getVersion());
        payload.setName(parcel.getName());
        payload.setArea(parcel.getArea());
        payload.setCropType(parcel.getCropType());
        payload.setFarmType(parcel.getFarmType());
        payload.setSoilType(parcel.getSoilType());
        payload.setOccurredAt(LocalDateTime.now());
        outboxService.publish(EventTypes.PARCEL_UPDATED, payload);
        return ResourceAssembler.toWeatherDTO(weather);
    }
}
