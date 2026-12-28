package com.agri.stress.infrastructure.persistence.mapper;

import com.agri.stress.domain.model.StressPrescription;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 农事处置处方 Mapper
 */
@Mapper
public interface StressPrescriptionMapper extends BaseMapper<StressPrescription> {
}
