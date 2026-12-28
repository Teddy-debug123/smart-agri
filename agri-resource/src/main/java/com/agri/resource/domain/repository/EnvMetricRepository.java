package com.agri.resource.domain.repository;

import com.agri.contracts.dto.MetricStatDTO;
import com.agri.resource.domain.model.EnvMetric;

import java.util.List;
import java.util.Map;

/**
 * 环境指标仓储端口
 */
public interface EnvMetricRepository {

    void insert(EnvMetric metric);

    EnvMetric findByIdempotent(String deviceNo, String metricCode, java.time.LocalDateTime collectTime);

    List<EnvMetric> selectLatestByParcel(Long parcelId);

    List<Map<String, Object>> selectDailyAvg(Long parcelId, String metricNameOrCode, Integer days);

    List<MetricStatDTO> selectMetricStats(Long parcelId);

    /**
     * 归档 retainDays 天前的数据，返回归档条数
     */
    int archiveOlderThan(int retainDays);
}
