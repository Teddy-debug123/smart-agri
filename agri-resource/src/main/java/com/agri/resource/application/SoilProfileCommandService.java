package com.agri.resource.application;

import cn.hutool.core.util.StrUtil;
import com.agri.common.util.UserContext;
import com.agri.contracts.common.ErrorCode;
import com.agri.contracts.dto.SoilProfileDTO;
import com.agri.contracts.event.EventTypes;
import com.agri.contracts.event.ParcelUpdatedPayload;
import com.agri.contracts.exception.ApiException;
import com.agri.resource.application.assembler.ResourceAssembler;
import com.agri.resource.domain.model.LandParcel;
import com.agri.resource.domain.model.SoilProfile;
import com.agri.resource.domain.repository.LandParcelRepository;
import com.agri.resource.infrastructure.audit.AuditLog;
import com.agri.resource.infrastructure.mq.OutboxService;
import com.agri.resource.infrastructure.persistence.mapper.SoilProfileMapper;
import com.agri.resource.interfaces.dto.SoilProfileRequest;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 土壤基础元数据命令服务
 */
@Service
public class SoilProfileCommandService {

    private final SoilProfileMapper soilMapper;
    private final LandParcelRepository parcelRepository;
    private final OutboxService outboxService;

    public SoilProfileCommandService(SoilProfileMapper soilMapper, LandParcelRepository parcelRepository,
                                     OutboxService outboxService) {
        this.soilMapper = soilMapper;
        this.parcelRepository = parcelRepository;
        this.outboxService = outboxService;
    }

    @Transactional(rollbackFor = Exception.class)
    @AuditLog(module = "resource", action = "soil_create")
    public SoilProfileDTO create(SoilProfileRequest req) {
        LandParcel parcel = requireParcel(req.getParcelId());
        SoilProfile soil = new SoilProfile();
        applyFields(req, soil);
        soil.setParcelId(req.getParcelId());
        soil.setVersion(1);
        soil.setSource("MANUAL");
        soil.setTraceId(MDC.get("traceId"));
        soil.setCreatedBy(operator());
        soil.setUpdatedBy(operator());
        soil.setCreateTime(LocalDateTime.now());
        soil.setUpdateTime(LocalDateTime.now());
        soil.setDeleted(0);
        soilMapper.insert(soil);
        publishParcelEvent(parcel, "SOIL_UPDATE");
        return ResourceAssembler.toSoilDTO(soil);
    }

    @Transactional(rollbackFor = Exception.class)
    @AuditLog(module = "resource", action = "soil_update")
    public SoilProfileDTO update(Long id, SoilProfileRequest req) {
        SoilProfile existing = soilMapper.selectById(id);
        if (existing == null) {
            throw new ApiException(ErrorCode.NOT_FOUND, "土壤记录不存在：" + id);
        }
        LandParcel parcel = requireParcel(existing.getParcelId());
        applyFields(req, existing);
        existing.setUpdatedBy(operator());
        existing.setTraceId(MDC.get("traceId"));
        existing.setUpdateTime(LocalDateTime.now());
        int expected = existing.getVersion() == null ? 1 : existing.getVersion();
        // version 由乐观锁 SQL 自增，避免实体赋值与 setSql 重复
        existing.setVersion(null);
        int rows = soilMapper.update(existing, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<SoilProfile>()
                .eq(SoilProfile::getId, id)
                .eq(SoilProfile::getVersion, expected)
                .setSql("version = version + 1"));
        if (rows == 0) {
            throw new ApiException(ErrorCode.CONFLICT, "土壤记录版本冲突，请刷新后重试");
        }
        publishParcelEvent(parcel, "SOIL_UPDATE");
        return ResourceAssembler.toSoilDTO(soilMapper.selectById(id));
    }

    private void applyFields(SoilProfileRequest req, SoilProfile soil) {
        if (req.getSoilType() != null) {
            soil.setSoilType(req.getSoilType());
        }
        if (req.getPh() != null) {
            soil.setPh(req.getPh());
        }
        if (req.getOrganicMatter() != null) {
            soil.setOrganicMatter(req.getOrganicMatter());
        }
        if (req.getNitrogen() != null) {
            soil.setNitrogen(req.getNitrogen());
        }
        if (req.getPhosphorus() != null) {
            soil.setPhosphorus(req.getPhosphorus());
        }
        if (req.getPotassium() != null) {
            soil.setPotassium(req.getPotassium());
        }
        if (req.getMoisture() != null) {
            soil.setMoisture(req.getMoisture());
        }
        if (req.getSamplingDepth() != null) {
            soil.setSamplingDepth(req.getSamplingDepth());
        }
        if (req.getSamplingTime() != null) {
            soil.setSamplingTime(req.getSamplingTime());
        }
    }

    private LandParcel requireParcel(Long parcelId) {
        LandParcel parcel = parcelRepository.findById(parcelId);
        if (parcel == null) {
            throw new ApiException(ErrorCode.NOT_FOUND, "地块不存在：" + parcelId);
        }
        return parcel;
    }

    private void publishParcelEvent(LandParcel parcel, String changeType) {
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
        payload.setOccurredAt(LocalDateTime.now());
        outboxService.publish(EventTypes.PARCEL_UPDATED, payload);
    }

    private String operator() {
        return StrUtil.blankToDefault(UserContext.getUsername(), "system");
    }
}
