package com.agri.resource.application;

import cn.hutool.core.util.StrUtil;
import com.agri.common.result.R;
import com.agri.common.util.UserContext;
import com.agri.contracts.common.ErrorCode;
import com.agri.contracts.dto.EnvMetricDTO;
import com.agri.contracts.event.EnvMetricUpdatedPayload;
import com.agri.contracts.event.EventTypes;
import com.agri.contracts.exception.ApiException;
import com.agri.resource.application.assembler.ResourceAssembler;
import com.agri.resource.domain.model.EnvMetric;
import com.agri.resource.domain.model.LandParcel;
import com.agri.resource.domain.model.MetricDefinition;
import com.agri.resource.domain.repository.EnvMetricRepository;
import com.agri.resource.domain.repository.LandParcelRepository;
import com.agri.resource.infrastructure.audit.AuditLog;
import com.agri.resource.infrastructure.client.DeviceClient;
import com.agri.resource.infrastructure.mq.OutboxService;
import com.agri.resource.interfaces.dto.EnvMetricReportRequest;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 环境指标命令服务：数据校验 + 设备校验（降级放行）+ 幂等入库 + 领域事件
 */
@Slf4j
@Service
public class EnvMetricCommandService {

    private final EnvMetricRepository metricRepository;
    private final LandParcelRepository parcelRepository;
    private final MetricDefinitionService metricDefinitionService;
    private final DeviceClient deviceClient;
    private final OutboxService outboxService;

    public EnvMetricCommandService(EnvMetricRepository metricRepository, LandParcelRepository parcelRepository,
                                   MetricDefinitionService metricDefinitionService, DeviceClient deviceClient,
                                   OutboxService outboxService) {
        this.metricRepository = metricRepository;
        this.parcelRepository = parcelRepository;
        this.metricDefinitionService = metricDefinitionService;
        this.deviceClient = deviceClient;
        this.outboxService = outboxService;
    }

    @Transactional(rollbackFor = Exception.class)
    @AuditLog(module = "resource", action = "env_metric_report")
    public EnvMetricDTO report(EnvMetricReportRequest req) {
        if (StrUtil.isBlank(req.getDeviceNo())) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "设备编号不能为空");
        }
        if (StrUtil.isBlank(req.getMetric())) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "指标不能为空");
        }
        if (req.getValue() == null) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "指标值不能为空");
        }
        MetricDefinition definition = metricDefinitionService.resolve(req.getMetric());
        validateValue(definition, req.getValue());

        Long parcelId = req.getParcelId() != null ? req.getParcelId() : req.getFarmId();
        boolean deviceDegraded = false;
        try {
            R<Map<String, Object>> deviceResp = deviceClient.byNo(req.getDeviceNo());
            if (deviceResp != null && Integer.valueOf(200).equals(deviceResp.getCode()) && deviceResp.getData() != null) {
                if (parcelId == null && deviceResp.getData().get("farmId") != null) {
                    parcelId = Long.valueOf(deviceResp.getData().get("farmId").toString());
                }
            } else if (deviceResp != null && Integer.valueOf(ErrorCode.DEPENDENCY_DEGRADED.getCode()).equals(deviceResp.getCode())) {
                deviceDegraded = true;
            } else {
                throw new ApiException(ErrorCode.NOT_FOUND, "设备未注册：" + req.getDeviceNo());
            }
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            // 设备服务不可用时降级放行，避免采集数据丢失
            log.warn("设备服务调用异常，降级放行 deviceNo={}, err={}", req.getDeviceNo(), e.getMessage());
            deviceDegraded = true;
        }
        if (deviceDegraded) {
            log.warn("设备服务处于降级状态，本次跳过注册校验与心跳 deviceNo={}", req.getDeviceNo());
        } else {
            try {
                deviceClient.heartbeat(req.getDeviceNo());
            } catch (Exception e) {
                log.warn("刷新设备心跳失败，不影响数据入库 deviceNo={}, err={}", req.getDeviceNo(), e.getMessage());
            }
        }
        if (parcelId == null) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "无法确定地块：请传入 parcelId/farmId 或确保设备已绑定地块");
        }
        LandParcel parcel = parcelRepository.findById(parcelId);
        if (parcel == null) {
            throw new ApiException(ErrorCode.NOT_FOUND, "地块不存在：" + parcelId);
        }
        LocalDateTime collectTime = req.getCollectTime() == null ? LocalDateTime.now() : req.getCollectTime();

        // 幂等：设备 + 指标 + 采集时间 唯一
        EnvMetric existing = metricRepository.findByIdempotent(req.getDeviceNo(), definition.getMetricCode(), collectTime);
        if (existing != null) {
            log.info("重复上报幂等返回 deviceNo={}, metric={}, collectTime={}",
                    req.getDeviceNo(), definition.getMetricCode(), collectTime);
            return ResourceAssembler.toEnvMetricDTO(existing);
        }

        String operator = StrUtil.blankToDefault(UserContext.getUsername(), "system");
        EnvMetric metric = new EnvMetric();
        metric.setParcelId(parcelId);
        metric.setFarmId(parcelId);
        metric.setDeviceNo(req.getDeviceNo());
        metric.setMetricCode(definition.getMetricCode());
        metric.setMetricName(definition.getMetricName());
        metric.setValue(req.getValue());
        metric.setUnit(StrUtil.isNotBlank(req.getUnit()) ? req.getUnit() : definition.getUnit());
        metric.setCollectTime(collectTime);
        metric.setQuality(1);
        metric.setVersion(1);
        metric.setSource("MANUAL".equalsIgnoreCase(req.getDeviceNo()) ? "MANUAL" : "SENSOR");
        metric.setTraceId(MDC.get("traceId"));
        metric.setCreatedBy(operator);
        metric.setCreateTime(LocalDateTime.now());
        try {
            metricRepository.insert(metric);
        } catch (DuplicateKeyException e) {
            EnvMetric duplicated = metricRepository.findByIdempotent(req.getDeviceNo(), definition.getMetricCode(), collectTime);
            if (duplicated != null) {
                return ResourceAssembler.toEnvMetricDTO(duplicated);
            }
            throw e;
        }

        EnvMetricUpdatedPayload payload = new EnvMetricUpdatedPayload();
        payload.setMetricId(metric.getId());
        payload.setParcelId(parcelId);
        payload.setDeviceNo(metric.getDeviceNo());
        payload.setMetricCode(metric.getMetricCode());
        payload.setMetricName(metric.getMetricName());
        payload.setValue(metric.getValue());
        payload.setUnit(metric.getUnit());
        payload.setCollectTime(metric.getCollectTime());
        outboxService.publish(EventTypes.ENV_METRIC_UPDATED, payload);
        return ResourceAssembler.toEnvMetricDTO(metric);
    }

    private void validateValue(MetricDefinition definition, java.math.BigDecimal value) {
        if (definition.getValidMin() != null && value.compareTo(definition.getValidMin()) < 0) {
            throw new ApiException(ErrorCode.DATA_OUT_OF_RANGE,
                    definition.getMetricName() + " 低于有效下限 " + definition.getValidMin());
        }
        if (definition.getValidMax() != null && value.compareTo(definition.getValidMax()) > 0) {
            throw new ApiException(ErrorCode.DATA_OUT_OF_RANGE,
                    definition.getMetricName() + " 超出有效上限 " + definition.getValidMax());
        }
    }
}
