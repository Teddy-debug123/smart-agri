package com.agri.resource.infrastructure.persistence.repository;

import com.agri.resource.domain.model.LandParcel;
import com.agri.resource.domain.repository.LandParcelRepository;
import com.agri.resource.infrastructure.persistence.mapper.LandParcelMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 地块台账仓储实现（MyBatis-Plus 适配器）
 */
@Repository
public class LandParcelRepositoryImpl implements LandParcelRepository {

    private final LandParcelMapper mapper;

    public LandParcelRepositoryImpl(LandParcelMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public LandParcel findById(Long id) {
        return mapper.selectById(id);
    }

    @Override
    public LandParcel findByParcelNo(String parcelNo) {
        return mapper.selectOne(new LambdaQueryWrapper<LandParcel>().eq(LandParcel::getParcelNo, parcelNo));
    }

    @Override
    public void insert(LandParcel parcel) {
        mapper.insert(parcel);
    }

    @Override
    public void bindFarmId(Long id, Long farmId) {
        mapper.update(null, new LambdaUpdateWrapper<LandParcel>()
                .eq(LandParcel::getId, id)
                .set(LandParcel::getFarmId, farmId));
    }

    @Override
    public int updateWithVersion(LandParcel parcel, int expectedVersion) {
        LambdaUpdateWrapper<LandParcel> uw = new LambdaUpdateWrapper<>();
        uw.eq(LandParcel::getId, parcel.getId())
                .eq(LandParcel::getVersion, expectedVersion)
                .set(LandParcel::getParcelNo, parcel.getParcelNo())
                .set(LandParcel::getName, parcel.getName())
                .set(LandParcel::getArea, parcel.getArea())
                .set(LandParcel::getAddress, parcel.getAddress())
                .set(LandParcel::getCropType, parcel.getCropType())
                .set(LandParcel::getFarmType, parcel.getFarmType())
                .set(LandParcel::getSoilType, parcel.getSoilType())
                .set(LandParcel::getIrrigationType, parcel.getIrrigationType())
                .set(LandParcel::getStatus, parcel.getStatus())
                .set(LandParcel::getLongitude, parcel.getLongitude())
                .set(LandParcel::getLatitude, parcel.getLatitude())
                .set(LandParcel::getUpdatedBy, parcel.getUpdatedBy())
                .set(LandParcel::getTraceId, parcel.getTraceId())
                .set(LandParcel::getUpdateTime, LocalDateTime.now())
                .setSql("version = version + 1");
        return mapper.update(null, uw);
    }

    @Override
    public int logicalDelete(Long id, int expectedVersion, String updatedBy, String traceId) {
        return mapper.logicalDelete(id, expectedVersion, updatedBy, traceId);
    }

    @Override
    public void archive(LandParcel parcel, String operator) {
        mapper.archiveInsert(parcel, operator);
    }

    @Override
    public List<LandParcel> listAll() {
        return mapper.selectList(new LambdaQueryWrapper<LandParcel>().orderByAsc(LandParcel::getId));
    }
}
