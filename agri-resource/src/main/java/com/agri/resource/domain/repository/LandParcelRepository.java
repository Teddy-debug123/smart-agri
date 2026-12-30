package com.agri.resource.domain.repository;

import com.agri.resource.domain.model.LandParcel;

import java.util.List;

public interface LandParcelRepository {

    LandParcel findById(Long id);

    LandParcel findByParcelNo(String parcelNo);

    void insert(LandParcel parcel);

    void bindFarmId(Long id, Long farmId);

    int updateWithVersion(LandParcel parcel, int expectedVersion);

    int logicalDelete(Long id, int expectedVersion, String updatedBy, String traceId);

    void archive(LandParcel parcel, String operator);

    List<LandParcel> listAll();
}
