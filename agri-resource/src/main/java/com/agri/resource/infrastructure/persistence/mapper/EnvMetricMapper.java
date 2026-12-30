package com.agri.resource.infrastructure.persistence.mapper;

import com.agri.contracts.dto.MetricStatDTO;
import com.agri.resource.domain.model.EnvMetric;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

public interface EnvMetricMapper extends BaseMapper<EnvMetric> {

    @Select("SELECT t.id, t.parcel_id, t.farm_id, t.device_no, t.metric_code, t.metric_name, t.value, t.unit, " +
            "t.collect_time, t.quality, t.version, t.source, t.trace_id, t.created_by, t.create_time " +
            "FROM t_env_metric t WHERE t.parcel_id = #{parcelId} " +
            "AND NOT EXISTS (SELECT 1 FROM t_env_metric t2 WHERE t2.parcel_id = t.parcel_id " +
            "  AND t2.metric_code = t.metric_code " +
            "  AND (t2.collect_time > t.collect_time OR (t2.collect_time = t.collect_time AND t2.id > t.id))) " +
            "ORDER BY t.metric_code")
    List<EnvMetric> selectLatestByParcel(@Param("parcelId") Long parcelId);

    @Select("SELECT DATE_FORMAT(collect_time, '%m-%d') AS day, ROUND(AVG(value), 1) AS avgValue " +
            "FROM t_env_metric WHERE parcel_id = #{parcelId} " +
            "AND (metric_code = #{metric} OR metric_name = #{metric}) " +
            "AND collect_time >= DATE_SUB(NOW(), INTERVAL #{days} DAY) " +
            "GROUP BY day ORDER BY day")
    List<Map<String, Object>> selectDailyAvg(@Param("parcelId") Long parcelId,
                                             @Param("metric") String metric,
                                             @Param("days") Integer days);

    @Select("SELECT metric_code, metric_name, unit, ROUND(AVG(value), 2) AS avg_value, " +
            "MAX(value) AS max_value, MIN(value) AS min_value, COUNT(*) AS sample_count " +
            "FROM t_env_metric WHERE parcel_id = #{parcelId} " +
            "GROUP BY metric_code, metric_name, unit ORDER BY metric_code")
    List<MetricStatDTO> selectMetricStats(@Param("parcelId") Long parcelId);

    @Insert("INSERT INTO t_env_metric_archive (original_id, parcel_id, farm_id, device_no, metric_code, metric_name, " +
            "value, unit, collect_time, quality, version, source, trace_id, created_by, create_time) " +
            "SELECT id, parcel_id, farm_id, device_no, metric_code, metric_name, value, unit, collect_time, " +
            "quality, version, source, trace_id, created_by, create_time FROM t_env_metric " +
            "WHERE collect_time < DATE_SUB(NOW(), INTERVAL #{retainDays} DAY)")
    int archiveOlderThan(@Param("retainDays") int retainDays);

    @Delete("DELETE FROM t_env_metric WHERE collect_time < DATE_SUB(NOW(), INTERVAL #{retainDays} DAY)")
    int deleteArchived(@Param("retainDays") int retainDays);
}
