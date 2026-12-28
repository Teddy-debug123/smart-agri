package com.agri.resource.application;

import cn.hutool.core.util.StrUtil;
import com.agri.common.util.UserContext;
import com.agri.contracts.common.ErrorCode;
import com.agri.contracts.dto.ParcelBaselineDTO;
import com.agri.contracts.dto.ParcelDTO;
import com.agri.contracts.event.EventTypes;
import com.agri.contracts.event.ParcelUpdatedPayload;
import com.agri.contracts.exception.ApiException;
import com.agri.resource.application.assembler.ResourceAssembler;
import com.agri.resource.domain.model.LandParcel;
import com.agri.resource.domain.model.ResourceSnapshot;
import com.agri.resource.domain.repository.LandParcelRepository;
import com.agri.resource.domain.repository.ResourceSnapshotRepository;
import com.agri.resource.infrastructure.audit.AuditLog;
import com.agri.resource.infrastructure.mq.OutboxService;
import com.agri.resource.interfaces.dto.ParcelCreateRequest;
import com.agri.resource.interfaces.dto.ParcelUpdateRequest;
import com.agri.resource.interfaces.dto.SnapshotDTO;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 地块台账命令服务（写侧）：新增/修改/删除/快照，变更写入 Outbox 并发布领域事件
 */
@Slf4j
@Service
public class ParcelCommandService {

    private final LandParcelRepository parcelRepository;
    private final ResourceBaselineService baselineService;
    private final ResourceSnapshotService snapshotService;
    private final OutboxService outboxService;
    private final ResourceSnapshotRepository snapshotRepository;

    public ParcelCommandService(LandParcelRepository parcelRepository, ResourceBaselineService baselineService,
                                ResourceSnapshotService snapshotService, OutboxService outboxService,
                                ResourceSnapshotRepository snapshotRepository) {
        this.parcelRepository = parcelRepository;
        this.baselineService = baselineService;
        this.snapshotService = snapshotService;
        this.outboxService = outboxService;
        this.snapshotRepository = snapshotRepository;
    }

    @Transactional(rollbackFor = Exception.class)
    @AuditLog(module = "resource", action = "snapshot_create")
    public SnapshotDTO createSnapshot(Long parcelId) {
        if (parcelRepository.findById(parcelId) == null) {
            throw new ApiException(ErrorCode.NOT_FOUND, "地块不存在：" + parcelId);
        }
        baselineService.getBaselineWithSnapshot(parcelId);
        return ResourceAssembler.toSnapshotDTO(snapshotRepository.findLatestByParcel(parcelId));
    }

    @Transactional(rollbackFor = Exception.class)
    @AuditLog(module = "resource", action = "parcel_create")
    public ParcelDTO create(ParcelCreateRequest req) {
        String operator = operator();
        String parcelNo = StrUtil.isBlank(req.getParcelNo())
                ? "P" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS"))
                : req.getParcelNo().trim();
        if (parcelRepository.findByParcelNo(parcelNo) != null) {
            throw new ApiException(ErrorCode.CONFLICT, "地块编码已存在：" + parcelNo);
        }
        if (req.getArea() == null || req.getArea().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "地块面积必须大于0");
        }
        LocalDateTime now = LocalDateTime.now();
        LandParcel parcel = new LandParcel();
        parcel.setParcelNo(parcelNo);
        parcel.setFarmId(req.getFarmId());
        parcel.setUserId(req.getUserId());
        parcel.setName(req.getName());
        parcel.setArea(req.getArea());
        parcel.setAddress(req.getAddress());
        parcel.setCropType(req.getCropType());
        parcel.setFarmType(req.getFarmType());
        parcel.setSoilType(req.getSoilType());
        parcel.setIrrigationType(req.getIrrigationType());
        parcel.setStatus(req.getStatus() == null ? 1 : req.getStatus());
        parcel.setLongitude(req.getLongitude());
        parcel.setLatitude(req.getLatitude());
        parcel.setVersion(1);
        parcel.setSource("MANUAL");
        parcel.setTraceId(MDC.get("traceId"));
        parcel.setCreatedBy(operator);
        parcel.setUpdatedBy(operator);
        parcel.setCreateTime(now);
        parcel.setUpdateTime(now);
        parcel.setDeleted(0);
        parcelRepository.insert(parcel);
        if (parcel.getFarmId() == null) {
            parcelRepository.bindFarmId(parcel.getId(), parcel.getId());
            parcel.setFarmId(parcel.getId());
        }
        Long snapshotId = createSnapshotAndPublish(parcel, "CREATE", operator);
        log.info("地块已创建 id={}, parcelNo={}, snapshotId={}", parcel.getId(), parcel.getParcelNo(), snapshotId);
        return ResourceAssembler.toParcelDTO(parcelRepository.findById(parcel.getId()));
    }

    @Transactional(rollbackFor = Exception.class)
    @AuditLog(module = "resource", action = "parcel_update")
    public ParcelDTO update(Long id, ParcelUpdateRequest req) {
        String operator = operator();
        LandParcel existing = parcelRepository.findById(id);
        if (existing == null) {
            throw new ApiException(ErrorCode.NOT_FOUND, "地块不存在：" + id);
        }
        int expectedVersion = existing.getVersion();
        if (req.getVersion() != null && !req.getVersion().equals(expectedVersion)) {
            throw new ApiException(ErrorCode.CONFLICT, "数据版本冲突，当前版本：" + expectedVersion);
        }
        if (StrUtil.isNotBlank(req.getParcelNo()) && !req.getParcelNo().equals(existing.getParcelNo())) {
            LandParcel another = parcelRepository.findByParcelNo(req.getParcelNo().trim());
            if (another != null && !another.getId().equals(id)) {
                throw new ApiException(ErrorCode.CONFLICT, "地块编码已存在：" + req.getParcelNo());
            }
            existing.setParcelNo(req.getParcelNo().trim());
        }
        if (req.getArea() != null) {
            if (req.getArea().compareTo(BigDecimal.ZERO) <= 0) {
                throw new ApiException(ErrorCode.VALIDATION_FAILED, "地块面积必须大于0");
            }
            existing.setArea(req.getArea());
        }
        if (req.getName() != null) {
            existing.setName(req.getName());
        }
        if (req.getAddress() != null) {
            existing.setAddress(req.getAddress());
        }
        if (req.getCropType() != null) {
            existing.setCropType(req.getCropType());
        }
        if (req.getFarmType() != null) {
            existing.setFarmType(req.getFarmType());
        }
        if (req.getSoilType() != null) {
            existing.setSoilType(req.getSoilType());
        }
        if (req.getIrrigationType() != null) {
            existing.setIrrigationType(req.getIrrigationType());
        }
        if (req.getStatus() != null) {
            existing.setStatus(req.getStatus());
        }
        if (req.getLongitude() != null) {
            existing.setLongitude(req.getLongitude());
        }
        if (req.getLatitude() != null) {
            existing.setLatitude(req.getLatitude());
        }
        existing.setTraceId(MDC.get("traceId"));
        existing.setUpdatedBy(operator);

        // 归档历史版本
        parcelRepository.archive(existing, operator);
        int rows = parcelRepository.updateWithVersion(existing, expectedVersion);
        if (rows == 0) {
            throw new ApiException(ErrorCode.CONFLICT, "数据已被其他请求修改，请刷新后重试");
        }
        LandParcel updated = parcelRepository.findById(id);
        createSnapshotAndPublish(updated, "UPDATE", operator);
        return ResourceAssembler.toParcelDTO(updated);
    }

    @Transactional(rollbackFor = Exception.class)
    @AuditLog(module = "resource", action = "parcel_delete")
    public void delete(Long id, Integer version) {
        String operator = operator();
        LandParcel existing = parcelRepository.findById(id);
        if (existing == null) {
            throw new ApiException(ErrorCode.NOT_FOUND, "地块不存在：" + id);
        }
        int expectedVersion = version == null ? existing.getVersion() : version;
        if (!expectedVersionEquals(existing, expectedVersion)) {
            throw new ApiException(ErrorCode.CONFLICT, "数据版本冲突，当前版本：" + existing.getVersion());
        }
        parcelRepository.archive(existing, operator);
        int rows = parcelRepository.logicalDelete(id, expectedVersion, operator, MDC.get("traceId"));
        if (rows == 0) {
            throw new ApiException(ErrorCode.CONFLICT, "数据已被其他请求修改，请刷新后重试");
        }
        ParcelUpdatedPayload payload = buildPayload(existing, "DELETE", null);
        outboxService.publish(EventTypes.PARCEL_UPDATED, payload);
    }

    private boolean expectedVersionEquals(LandParcel parcel, int expectedVersion) {
        return parcel.getVersion() != null && parcel.getVersion() == expectedVersion;
    }

    private Long createSnapshotAndPublish(LandParcel parcel, String changeType, String operator) {
        ParcelBaselineDTO baseline = baselineService.buildBaseline(parcel.getId());
        ResourceSnapshot snapshot = snapshotService.createSnapshot(baseline, "PARCEL_UPDATE", operator);
        ParcelUpdatedPayload payload = buildPayload(parcel, changeType, snapshot.getId());
        outboxService.publish(EventTypes.PARCEL_UPDATED, payload);
        return snapshot.getId();
    }

    private ParcelUpdatedPayload buildPayload(LandParcel parcel, String changeType, Long snapshotId) {
        ParcelUpdatedPayload payload = new ParcelUpdatedPayload();
        payload.setParcelId(parcel.getId());
        payload.setParcelNo(parcel.getParcelNo());
        payload.setChangeType(changeType);
        payload.setVersion(parcel.getVersion());
        payload.setName(parcel.getName());
        payload.setArea(parcel.getArea());
        payload.setCropType(parcel.getCropType());
        payload.setFarmType(parcel.getFarmType());
        payload.setSoilType(parcel.getSoilType());
        payload.setSnapshotId(snapshotId);
        payload.setOccurredAt(LocalDateTime.now());
        return payload;
    }

    private String operator() {
        return StrUtil.blankToDefault(UserContext.getUsername(), "system");
    }
}
