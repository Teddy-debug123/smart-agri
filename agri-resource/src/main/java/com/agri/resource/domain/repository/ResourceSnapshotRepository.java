package com.agri.resource.domain.repository;

import com.agri.resource.domain.model.ResourceSnapshot;

import java.util.List;

/**
 * 资源快照仓储端口
 */
public interface ResourceSnapshotRepository {

    void insert(ResourceSnapshot snapshot);

    ResourceSnapshot findLatestByParcel(Long parcelId);

    List<ResourceSnapshot> listByParcel(Long parcelId, int limit);
}
