package com.agri.resource.domain.repository;

import com.agri.resource.domain.model.SuitabilityBinding;

public interface SuitabilityBindingRepository {

    SuitabilityBinding findByParcelId(Long parcelId);

    void insert(SuitabilityBinding binding);

    void updateById(SuitabilityBinding binding);
}
