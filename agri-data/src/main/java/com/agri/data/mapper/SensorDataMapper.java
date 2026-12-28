package com.agri.data.mapper;

import com.agri.data.entity.SensorData;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

public interface SensorDataMapper extends BaseMapper<SensorData> {

    /**
     * 每个指标取最新一条
     */
    @Select("SELECT t.id, t.device_no, t.farm_id, t.metric, t.value, t.unit, t.collect_time " +
            "FROM t_sensor_data t " +
            "WHERE t.farm_id = #{farmId} " +
            "  AND NOT EXISTS (SELECT 1 FROM t_sensor_data t2 " +
            "                  WHERE t2.farm_id = t.farm_id AND t2.metric = t.metric " +
            "                    AND (t2.collect_time > t.collect_time " +
            "                         OR (t2.collect_time = t.collect_time AND t2.id > t.id))) " +
            "ORDER BY t.id")
    List<SensorData> selectLatestByFarm(@Param("farmId") Long farmId);

    /**
     * 近 N 天某指标的日均值
     */
    @Select("SELECT DATE_FORMAT(collect_time, '%m-%d') AS day, ROUND(AVG(value), 1) AS avgValue " +
            "FROM t_sensor_data " +
            "WHERE farm_id = #{farmId} AND metric = #{metric} " +
            "  AND collect_time >= DATE_SUB(NOW(), INTERVAL #{days} DAY) " +
            "GROUP BY day ORDER BY day")
    List<Map<String, Object>> selectDailyAvg(@Param("farmId") Long farmId,
                                             @Param("metric") String metric,
                                             @Param("days") Integer days);

    /**
     * 某地块各指标统计
     */
    @Select("SELECT metric, ROUND(AVG(value), 1) AS avgValue, ROUND(MAX(value), 1) AS `maxValue`, " +
            "       ROUND(MIN(value), 1) AS `minValue`, COUNT(*) AS `total` " +
            "FROM t_sensor_data WHERE farm_id = #{farmId} GROUP BY metric")
    List<Map<String, Object>> selectSummary(@Param("farmId") Long farmId);
}
