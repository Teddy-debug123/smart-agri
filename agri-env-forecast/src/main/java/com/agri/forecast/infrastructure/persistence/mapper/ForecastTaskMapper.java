package com.agri.forecast.infrastructure.persistence.mapper;

import com.agri.forecast.domain.model.ForecastTask;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 推演任务 Mapper
 */
@Mapper
public interface ForecastTaskMapper extends BaseMapper<ForecastTask> {
}
