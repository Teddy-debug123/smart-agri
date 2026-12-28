package com.agri.resource.application;

import com.agri.contracts.common.PageQuery;
import com.agri.contracts.common.PageResult;
import com.agri.contracts.dto.EnvMetricDTO;
import com.agri.contracts.dto.MetricStatDTO;
import com.agri.resource.application.assembler.ResourceAssembler;
import com.agri.resource.domain.model.EnvMetric;
import com.agri.resource.domain.repository.EnvMetricRepository;
import com.agri.resource.infrastructure.persistence.mapper.EnvMetricMapper;
import com.agri.resource.interfaces.dto.LegacySensorDataDTO;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 环境指标查询服务（读侧）：分页/过滤/排序、最新值、统计与旧接口兼容适配
 */
@Service
public class EnvMetricQueryService {

    private static final Map<String, String> SORT_WHITELIST = new LinkedHashMap<>();

    static {
        SORT_WHITELIST.put("id", "id");
        SORT_WHITELIST.put("collectTime", "collect_time");
        SORT_WHITELIST.put("value", "value");
        SORT_WHITELIST.put("createTime", "create_time");
    }

    private final EnvMetricMapper metricMapper;
    private final EnvMetricRepository metricRepository;

    public EnvMetricQueryService(EnvMetricMapper metricMapper, EnvMetricRepository metricRepository) {
        this.metricMapper = metricMapper;
        this.metricRepository = metricRepository;
    }

    public PageResult<EnvMetricDTO> page(PageQuery query, Long parcelId, Long farmId, String metric,
                                         String deviceNo, LocalDateTime startTime, LocalDateTime endTime) {
        int pageNo = query.safePage();
        int pageSize = query.safeSize();
        String sort = query.resolveSort(SORT_WHITELIST, "collectTime,desc");
        Long targetParcelId = parcelId != null ? parcelId : farmId;
        LambdaQueryWrapper<EnvMetric> wrapper = new LambdaQueryWrapper<EnvMetric>()
                .eq(targetParcelId != null, EnvMetric::getParcelId, targetParcelId)
                .eq(deviceNo != null && !deviceNo.isEmpty(), EnvMetric::getDeviceNo, deviceNo)
                .ge(startTime != null, EnvMetric::getCollectTime, startTime)
                .le(endTime != null, EnvMetric::getCollectTime, endTime);
        if (metric != null && !metric.trim().isEmpty()) {
            String m = metric.trim();
            wrapper.and(w -> w.eq(EnvMetric::getMetricCode, m).or().eq(EnvMetric::getMetricName, m));
        }
        wrapper.last("ORDER BY " + sort);
        Page<EnvMetric> result = metricMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        List<EnvMetricDTO> records = result.getRecords().stream()
                .map(ResourceAssembler::toEnvMetricDTO).collect(Collectors.toList());
        return PageResult.of(records, result.getTotal(), pageNo, pageSize, sort);
    }

    public List<EnvMetricDTO> latest(Long parcelId) {
        return metricRepository.selectLatestByParcel(parcelId).stream()
                .map(ResourceAssembler::toEnvMetricDTO).collect(Collectors.toList());
    }

    public List<MetricStatDTO> statsSummary(Long parcelId) {
        return buildStats(parcelId).values().stream().collect(Collectors.toList());
    }

    public Map<String, MetricStatDTO> buildStats(Long parcelId) {
        List<MetricStatDTO> stats = metricRepository.selectMetricStats(parcelId);
        Map<String, java.math.BigDecimal> latestMap = new LinkedHashMap<>();
        for (EnvMetric m : metricRepository.selectLatestByParcel(parcelId)) {
            latestMap.put(m.getMetricCode(), m.getValue());
        }
        Map<String, MetricStatDTO> result = new LinkedHashMap<>();
        for (MetricStatDTO stat : stats) {
            stat.setLatestValue(latestMap.get(stat.getMetricCode()));
            result.put(stat.getMetricCode(), stat);
        }
        return result;
    }

    public List<Map<String, Object>> dailyAvg(Long parcelId, String metric, Integer days) {
        return metricRepository.selectDailyAvg(parcelId, metric, days == null || days < 1 ? 7 : Math.min(days, 90));
    }

    /* ---------------- 兼容原 /data/** 接口 ---------------- */

    public List<LegacySensorDataDTO> legacyList(Long farmId, String metric, Integer limit) {
        LambdaQueryWrapper<EnvMetric> wrapper = new LambdaQueryWrapper<EnvMetric>()
                .eq(EnvMetric::getParcelId, farmId)
                .orderByDesc(EnvMetric::getCollectTime);
        if (metric != null && !metric.isEmpty()) {
            wrapper.and(w -> w.eq(EnvMetric::getMetricName, metric).or().eq(EnvMetric::getMetricCode, metric));
        }
        wrapper.last("limit " + Math.min(limit == null ? 50 : Math.max(limit, 1), 500));
        return metricMapper.selectList(wrapper).stream().map(ResourceAssembler::toLegacyDTO).collect(Collectors.toList());
    }

    public List<LegacySensorDataDTO> legacyLatest(Long farmId) {
        return metricRepository.selectLatestByParcel(farmId).stream()
                .map(ResourceAssembler::toLegacyDTO).collect(Collectors.toList());
    }

    public List<Map<String, Object>> legacySummary(Long farmId) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (MetricStatDTO stat : metricRepository.selectMetricStats(farmId)) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("metric", stat.getMetricName());
            row.put("avgValue", stat.getAvgValue());
            row.put("maxValue", stat.getMaxValue());
            row.put("minValue", stat.getMinValue());
            row.put("total", stat.getSampleCount());
            result.add(row);
        }
        return result;
    }
}
