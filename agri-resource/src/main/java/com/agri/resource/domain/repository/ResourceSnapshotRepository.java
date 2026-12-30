package com.agri.resource.domain.repository;

import com.agri.resource.domain.model.ResourceSnapshot;

import java.util.List;

public interface ResourceSnapshotRepository {

    void insert(ResourceSnapshot snapshot);

    ResourceSnapshot findLatestByParcel(Long parcelId);

    List<ResourceSnapshot> listByParcel(Long parcelId, int limit);
}
