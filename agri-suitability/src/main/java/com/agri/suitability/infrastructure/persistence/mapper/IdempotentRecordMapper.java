package com.agri.suitability.infrastructure.persistence.mapper;

import com.agri.suitability.domain.model.IdempotentRecord;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

/**
 * 命令幂等记录 Mapper
 */
public interface IdempotentRecordMapper extends BaseMapper<IdempotentRecord> {
}
