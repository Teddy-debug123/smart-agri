package com.agri.resource.application;

import com.agri.contracts.common.ErrorCode;
import com.agri.contracts.common.PageQuery;
import com.agri.contracts.common.PageResult;
import com.agri.contracts.dto.ParcelBaselineDTO;
import com.agri.contracts.dto.ParcelDTO;
import com.agri.contracts.dto.SuitabilityBindingDTO;
import com.agri.contracts.exception.ApiException;
import com.agri.resource.application.assembler.ResourceAssembler;
import com.agri.resource.domain.model.LandParcel;
import com.agri.resource.domain.repository.LandParcelRepository;
import com.agri.resource.domain.repository.ResourceSnapshotRepository;
import com.agri.resource.infrastructure.persistence.mapper.LandParcelMapper;
import com.agri.resource.interfaces.dto.SnapshotDTO;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 地块台账查询服务（读侧，CQRS Query）
 */
@Service
public class ParcelQueryService {

    private static final Map<String, String> SORT_WHITELIST = new LinkedHashMap<>();

    static {
        SORT_WHITELIST.put("id", "id");
        SORT_WHITELIST.put("createTime", "create_time");
        SORT_WHITELIST.put("updateTime", "update_time");
        SORT_WHITELIST.put("area", "area");
        SORT_WHITELIST.put("name", "name");
        SORT_WHITELIST.put("version", "version");
    }

    private final LandParcelMapper parcelMapper;
    private final LandParcelRepository parcelRepository;
    private final ResourceSnapshotRepository snapshotRepository;
    private final ResourceBaselineService baselineService;
    private final SuitabilityBindingService bindingService;

    public ParcelQueryService(LandParcelMapper parcelMapper, LandParcelRepository parcelRepository,
                              ResourceSnapshotRepository snapshotRepository, ResourceBaselineService baselineService,
                              SuitabilityBindingService bindingService) {
        this.parcelMapper = parcelMapper;
        this.parcelRepository = parcelRepository;
        this.snapshotRepository = snapshotRepository;
        this.baselineService = baselineService;
        this.bindingService = bindingService;
    }

    public PageResult<ParcelDTO> page(PageQuery query, String keyword, String cropType, Integer farmType,
                                      Integer status, String soilType) {
        int pageNo = query.safePage();
        int pageSize = query.safeSize();
        String sort = query.resolveSort(SORT_WHITELIST, "createTime,desc");
        String kw = keyword != null ? keyword : query.getKeyword();
        LambdaQueryWrapper<LandParcel> wrapper = new LambdaQueryWrapper<>();
        if (kw != null && !kw.trim().isEmpty()) {
            String like = kw.trim();
            wrapper.and(w -> w.like(LandParcel::getName, like)
                    .or().like(LandParcel::getParcelNo, like)
                    .or().like(LandParcel::getAddress, like));
        }
        wrapper.eq(cropType != null && !cropType.isEmpty(), LandParcel::getCropType, cropType)
                .eq(farmType != null, LandParcel::getFarmType, farmType)
                .eq(status != null, LandParcel::getStatus, status)
                .eq(soilType != null && !soilType.isEmpty(), LandParcel::getSoilType, soilType)
                .last("ORDER BY " + sort);
        Page<LandParcel> result = parcelMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        List<ParcelDTO> records = result.getRecords().stream()
                .map(ResourceAssembler::toParcelDTO).collect(Collectors.toList());
        return PageResult.of(records, result.getTotal(), pageNo, pageSize, sort);
    }

    public ParcelDTO getById(Long id) {
        LandParcel parcel = parcelRepository.findById(id);
        if (parcel == null) {
            throw new ApiException(ErrorCode.NOT_FOUND, "地块不存在：" + id);
        }
        return ResourceAssembler.toParcelDTO(parcel);
    }

    public List<SnapshotDTO> listSnapshots(Long parcelId, int limit) {
        if (parcelRepository.findById(parcelId) == null) {
            throw new ApiException(ErrorCode.NOT_FOUND, "地块不存在：" + parcelId);
        }
        List<SnapshotDTO> list = snapshotRepository.listByParcel(parcelId, limit).stream()
                .map(ResourceAssembler::toSnapshotDTO).collect(Collectors.toList());
        return list.isEmpty() ? Collections.emptyList() : list;
    }

    public ParcelBaselineDTO getBaseline(Long parcelId) {
        return baselineService.getBaselineWithSnapshot(parcelId);
    }

    public SuitabilityBindingDTO getBinding(Long parcelId) {
        return bindingService.getByParcel(parcelId);
    }
}
