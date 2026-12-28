package com.agri.resource.infrastructure.persistence.repository;

import com.agri.contracts.dto.MetricStatDTO;
import com.agri.resource.domain.model.EnvMetric;
import com.agri.resource.domain.repository.EnvMetricRepository;
import com.agri.resource.infrastructure.persistence.mapper.EnvMetricMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 环境指标仓储实现
 */
@Repository
public class EnvMetricRepositoryImpl implements EnvMetricRepository {

    private final EnvMetricMapper mapper;

    public EnvMetricRepositoryImpl(EnvMetricMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public void insert(EnvMetric metric) {
        mapper.insert(metric);
    }

    @Override
    public EnvMetric findByIdempotent(String deviceNo, String metricCode, LocalDateTime collectTime) {
        return mapper.selectOne(new LambdaQueryWrapper<EnvMetric>()
                .eq(EnvMetric::getDeviceNo, deviceNo)
                .eq(EnvMetric::getMetricCode, metricCode)
                .eq(EnvMetric::getCollectTime, collectTime)
                .last("limit 1"));
    }

    @Override
    public List<EnvMetric> selectLatestByParcel(Long parcelId) {
        return mapper.selectLatestByParcel(parcelId);
    }

    @Override
    public List<Map<String, Object>> selectDailyAvg(Long parcelId, String metricNameOrCode, Integer days) {
        return mapper.selectDailyAvg(parcelId, metricNameOrCode, days);
    }

    @Override
    public List<MetricStatDTO> selectMetricStats(Long parcelId) {
        return mapper.selectMetricStats(parcelId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int archiveOlderThan(int retainDays) {
        int archived = mapper.archiveOlderThan(retainDays);
        if (archived > 0) {
            mapper.deleteArchived(retainDays);
        }
        return archived;
    }
}
