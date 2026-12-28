package com.agri.resource.domain.repository;

import com.agri.resource.domain.model.LandParcel;

import java.util.List;

/**
 * 地块台账仓储端口（领域层定义，基础设施层实现）
 */
public interface LandParcelRepository {

    LandParcel findById(Long id);

    LandParcel findByParcelNo(String parcelNo);

    void insert(LandParcel parcel);

    /** 兼容原 farm_id 基线：新建地块后绑定 farmId = id，不递增业务版本 */
    void bindFarmId(Long id, Long farmId);

    /**
     * 基于版本号的乐观锁更新，返回影响行数（0 表示版本冲突）
     */
    int updateWithVersion(LandParcel parcel, int expectedVersion);

    int logicalDelete(Long id, int expectedVersion, String updatedBy, String traceId);

    /**
     * 归档历史版本
     */
    void archive(LandParcel parcel, String operator);

    List<LandParcel> listAll();
}
