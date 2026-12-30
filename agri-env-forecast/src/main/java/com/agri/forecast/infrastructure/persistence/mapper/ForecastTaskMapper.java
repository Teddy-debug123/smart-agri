package com.agri.forecast.infrastructure.persistence.mapper;

import com.agri.forecast.domain.model.ForecastTask;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ForecastTaskMapper extends BaseMapper<ForecastTask> {
}
