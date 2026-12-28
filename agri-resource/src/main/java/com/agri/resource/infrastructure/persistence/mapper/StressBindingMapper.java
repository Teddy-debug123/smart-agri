package com.agri.resource.infrastructure.persistence.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Map;

/**
 * 胁迫事件快照绑定 Mapper：记录诊断结论与原始时序主键区间
 */
@Mapper
public interface StressBindingMapper {

    @Insert("INSERT INTO t_stress_binding (parcel_id, diagnosis_no, source_service, stress_level, window_start, window_end, " +
            "metric_id_start, metric_id_end, sample_count, create_time) VALUES (#{parcelId}, #{diagnosisNo}, 'agri-stress', " +
            "#{stressLevel}, #{windowStart}, #{windowEnd}, #{metricIdStart}, #{metricIdEnd}, #{sampleCount}, NOW()) " +
            "ON DUPLICATE KEY UPDATE stress_level = #{stressLevel}, window_start = #{windowStart}, window_end = #{windowEnd}, " +
            "metric_id_start = #{metricIdStart}, metric_id_end = #{metricIdEnd}, sample_count = #{sampleCount}")
    int upsert(@Param("parcelId") Long parcelId, @Param("diagnosisNo") String diagnosisNo,
               @Param("stressLevel") String stressLevel, @Param("windowStart") String windowStart,
               @Param("windowEnd") String windowEnd, @Param("metricIdStart") Long metricIdStart,
               @Param("metricIdEnd") Long metricIdEnd, @Param("sampleCount") Integer sampleCount);

    @Select("SELECT parcel_id AS parcelId, diagnosis_no AS diagnosisNo, stress_level AS stressLevel, " +
            "window_start AS windowStart, window_end AS windowEnd, metric_id_start AS metricIdStart, " +
            "metric_id_end AS metricIdEnd, sample_count AS sampleCount, create_time AS createTime " +
            "FROM t_stress_binding WHERE parcel_id = #{parcelId} ORDER BY id DESC LIMIT 1")
    Map<String, Object> latest(@Param("parcelId") Long parcelId);
}
