package com.agri.resource.infrastructure.persistence.repository;

import com.agri.resource.domain.model.ResourceSnapshot;
import com.agri.resource.domain.repository.ResourceSnapshotRepository;
import com.agri.resource.infrastructure.persistence.mapper.ResourceSnapshotMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 资源快照仓储实现
 */
@Repository
public class ResourceSnapshotRepositoryImpl implements ResourceSnapshotRepository {

    private final ResourceSnapshotMapper mapper;

    public ResourceSnapshotRepositoryImpl(ResourceSnapshotMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public void insert(ResourceSnapshot snapshot) {
        mapper.insert(snapshot);
    }

    @Override
    public ResourceSnapshot findLatestByParcel(Long parcelId) {
        List<ResourceSnapshot> list = mapper.selectList(new LambdaQueryWrapper<ResourceSnapshot>()
                .eq(ResourceSnapshot::getParcelId, parcelId)
                .orderByDesc(ResourceSnapshot::getCreateTime)
                .orderByDesc(ResourceSnapshot::getId)
                .last("limit 1"));
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public List<ResourceSnapshot> listByParcel(Long parcelId, int limit) {
        return mapper.selectList(new LambdaQueryWrapper<ResourceSnapshot>()
                .eq(ResourceSnapshot::getParcelId, parcelId)
                .orderByDesc(ResourceSnapshot::getCreateTime)
                .orderByDesc(ResourceSnapshot::getId)
                .last("limit " + Math.min(Math.max(limit, 1), 200)));
    }
}
