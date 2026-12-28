package com.agri.forecast.infrastructure.persistence.mapper;

import com.agri.forecast.domain.model.ForecastPlan;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 调控预案 Mapper
 */
@Mapper
public interface ForecastPlanMapper extends BaseMapper<ForecastPlan> {
}
