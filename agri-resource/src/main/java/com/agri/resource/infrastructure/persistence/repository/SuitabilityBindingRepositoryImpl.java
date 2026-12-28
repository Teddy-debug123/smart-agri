package com.agri.resource.infrastructure.persistence.repository;

import com.agri.resource.domain.model.SuitabilityBinding;
import com.agri.resource.domain.repository.SuitabilityBindingRepository;
import com.agri.resource.infrastructure.persistence.mapper.SuitabilityBindingMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Repository;

/**
 * 适宜性评估关联绑定仓储实现
 */
@Repository
public class SuitabilityBindingRepositoryImpl implements SuitabilityBindingRepository {

    private final SuitabilityBindingMapper mapper;

    public SuitabilityBindingRepositoryImpl(SuitabilityBindingMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public SuitabilityBinding findByParcelId(Long parcelId) {
        return mapper.selectOne(new LambdaQueryWrapper<SuitabilityBinding>()
                .eq(SuitabilityBinding::getParcelId, parcelId)
                .last("limit 1"));
    }

    @Override
    public void insert(SuitabilityBinding binding) {
        mapper.insert(binding);
    }

    @Override
    public void updateById(SuitabilityBinding binding) {
        mapper.updateById(binding);
    }
}
