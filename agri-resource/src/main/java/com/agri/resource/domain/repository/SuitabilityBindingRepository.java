package com.agri.resource.domain.repository;

import com.agri.resource.domain.model.SuitabilityBinding;

/**
 * 适宜性评估关联绑定仓储端口
 */
public interface SuitabilityBindingRepository {

    SuitabilityBinding findByParcelId(Long parcelId);

    void insert(SuitabilityBinding binding);

    void updateById(SuitabilityBinding binding);
}
