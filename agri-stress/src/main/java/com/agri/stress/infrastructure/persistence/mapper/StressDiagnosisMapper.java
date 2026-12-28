package com.agri.stress.infrastructure.persistence.mapper;

import com.agri.stress.domain.model.StressDiagnosis;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 胁迫诊断写/读模型 Mapper
 */
@Mapper
public interface StressDiagnosisMapper extends BaseMapper<StressDiagnosis> {
}
