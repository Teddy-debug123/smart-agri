package com.agri.stress.infrastructure.persistence.mapper;

import com.agri.stress.domain.model.StressEventRecord;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 单类胁迫事件 Mapper
 */
@Mapper
public interface StressEventMapper extends BaseMapper<StressEventRecord> {
}
