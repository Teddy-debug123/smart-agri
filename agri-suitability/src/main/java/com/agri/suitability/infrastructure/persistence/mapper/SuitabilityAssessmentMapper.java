package com.agri.suitability.infrastructure.persistence.mapper;

import com.agri.suitability.domain.model.SuitabilityAssessment;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * 适宜性评估 Mapper
 */
public interface SuitabilityAssessmentMapper extends BaseMapper<SuitabilityAssessment> {

    @Select("SELECT COUNT(*) AS total, COUNT(DISTINCT parcel_id) AS covered_parcels, " +
            "ROUND(AVG(total_score), 2) AS avg_score FROM t_suitability_assessment WHERE deleted = 0")
    Map<String, Object> selectOverview();

    @Select("SELECT grade AS k, COUNT(*) AS v FROM t_suitability_assessment WHERE deleted = 0 GROUP BY grade")
    List<Map<String, Object>> selectGradeDistribution();

    @Select("SELECT risk_level AS k, COUNT(*) AS v FROM t_suitability_assessment WHERE deleted = 0 GROUP BY risk_level")
    List<Map<String, Object>> selectRiskDistribution();
}
