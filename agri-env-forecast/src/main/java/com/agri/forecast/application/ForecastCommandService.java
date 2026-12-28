package com.agri.forecast.application;

import com.agri.contracts.common.ApiResponse;
import com.agri.contracts.common.PageResult;
import com.agri.contracts.dto.EnvMetricDTO;
import com.agri.contracts.event.EventTypes;
import com.agri.forecast.domain.model.ForecastPlan;
import com.agri.forecast.domain.model.ForecastSeries;
import com.agri.forecast.domain.model.ForecastTask;
import com.agri.forecast.domain.model.StressPrecheck;
import com.agri.forecast.domain.service.AdaptationPlanBuilder;
import com.agri.forecast.domain.service.ForecastOutcome;
import com.agri.forecast.domain.service.ForecastPoint;
import com.agri.forecast.domain.service.SamplePoint;
import com.agri.forecast.domain.service.TrendForecastEngine;
import com.agri.forecast.infrastructure.client.AlertWriteClient;
import com.agri.forecast.infrastructure.client.FarmMetaClient;
import com.agri.forecast.infrastructure.client.ResourceHistoryClient;
import com.agri.forecast.infrastructure.client.StressPredictClient;
import com.agri.forecast.infrastructure.client.WeatherProvider;
import com.agri.forecast.infrastructure.config.ForecastProperties;
import com.agri.forecast.infrastructure.mq.ForecastEventPublisher;
import com.agri.forecast.infrastructure.persistence.mapper.ForecastPlanMapper;
import com.agri.forecast.infrastructure.persistence.mapper.ForecastSeriesMapper;
import com.agri.forecast.infrastructure.persistence.mapper.ForecastTaskMapper;
import com.agri.forecast.infrastructure.persistence.mapper.StressPrecheckMapper;
import com.agri.forecast.interfaces.dto.CreateTaskRequest;
import com.agri.forecast.interfaces.dto.TaskVO;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * 推演命令服务（写侧）：任务排队、异步推演、预胁迫协同、预案生成、风险预告
 */
@Slf4j
@Service
public class ForecastCommandService {

    private static final DateTimeFormatter NO_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final ForecastTaskMapper taskMapper;
    private final ForecastSeriesMapper seriesMapper;
    private final StressPrecheckMapper precheckMapper;
    private final ForecastPlanMapper planMapper;
    private final ResourceHistoryClient resourceClient;
    private final FarmMetaClient farmClient;
    private final StressPredictClient stressClient;
    private final AlertWriteClient alertClient;
    private final WeatherProvider weatherProvider;
    private final TrendForecastEngine engine;
    private final AdaptationPlanBuilder planBuilder;
    private final ForecastEventPublisher eventPublisher;
    private final ForecastProperties properties;
    private final ObjectMapper objectMapper;
    private final Semaphore gate;

    public ForecastCommandService(ForecastTaskMapper taskMapper, ForecastSeriesMapper seriesMapper,
                                  StressPrecheckMapper precheckMapper, ForecastPlanMapper planMapper,
                                  ResourceHistoryClient resourceClient, FarmMetaClient farmClient,
                                  StressPredictClient stressClient, AlertWriteClient alertClient,
                                  WeatherProvider weatherProvider, TrendForecastEngine engine,
                                  AdaptationPlanBuilder planBuilder, ForecastEventPublisher eventPublisher,
                                  ForecastProperties properties, ObjectMapper objectMapper) {
        this.taskMapper = taskMapper;
        this.seriesMapper = seriesMapper;
        this.precheckMapper = precheckMapper;
        this.planMapper = planMapper;
        this.resourceClient = resourceClient;
        this.farmClient = farmClient;
        this.stressClient = stressClient;
        this.alertClient = alertClient;
        this.weatherProvider = weatherProvider;
        this.engine = engine;
        this.planBuilder = planBuilder;
        this.eventPublisher = eventPublisher;
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.gate = new Semaphore(Math.max(1, properties.getMaxConcurrency()));
    }

    @Transactional
    public TaskVO create(CreateTaskRequest req) {
        ForecastTask task = new ForecastTask();
        task.setTaskNo("FC" + LocalDateTime.now().format(NO_FMT) + req.getParcelId());
        task.setParcelId(req.getParcelId());
        int horizon = req.getHorizonHours() == null ? 24 : Math.max(3, Math.min(req.getHorizonHours(), 48));
        task.setHorizonHours(horizon);
        task.setScenario(req.getScenario() == null ? "NORMAL" : req.getScenario());
        task.setStatus("QUEUED");
        task.setProgress(0);
        task.setDegradeMode(0);
        task.setQueuedAt(LocalDateTime.now());
        taskMapper.insert(task);
        return ForecastAssembler.toVO(task, Collections.emptyList(), Collections.emptyList(),
                Collections.emptyList());
    }

    /**
     * 同步/异步执行推演任务（受并发闸门限制）
     */
    public void execute(Long taskId) {
        ForecastTask task = taskMapper.selectById(taskId);
        if (task == null) {
            return;
        }
        boolean acquired = false;
        try {
            acquired = gate.tryAcquire(30, TimeUnit.SECONDS);
            if (!acquired) {
                fail(task, "推演排队超时，请稍后重试");
                return;
            }
            task.setStatus("RUNNING");
            task.setProgress(10);
            task.setStartedAt(LocalDateTime.now());
            taskMapper.updateById(task);

            LocalDateTime anchor = latestAnchor(task.getParcelId());
            List<SamplePoint> history = history(task.getParcelId(), anchor);
            if (history.isEmpty()) {
                fail(task, "地块无历史时序，无法推演");
                return;
            }
            Map<String, Double> weather = weatherProvider.fetch(task.getParcelId());
            boolean greenhouse = isGreenhouse(task.getParcelId());
            task.setProgress(35);
            taskMapper.updateById(task);

            ForecastOutcome outcome = engine.forecast(history, anchor, task.getHorizonHours(), weather, greenhouse);
            task.setProgress(55);
            taskMapper.updateById(task);

            planMapper.delete(new LambdaQueryWrapper<ForecastPlan>().eq(ForecastPlan::getTaskId, taskId));
            precheckMapper.delete(new LambdaQueryWrapper<StressPrecheck>().eq(StressPrecheck::getTaskId, taskId));
            seriesMapper.delete(new LambdaQueryWrapper<ForecastSeries>().eq(ForecastSeries::getTaskId, taskId));
            for (ForecastPoint p : outcome.allPoints()) {
                ForecastSeries s = new ForecastSeries();
                s.setTaskId(taskId);
                s.setMetricCode(p.getMetricCode());
                s.setForecastTime(p.getTime());
                s.setValue(p.getValue());
                s.setLowerBound(p.getLowerBound());
                s.setUpperBound(p.getUpperBound());
                s.setConfidence(p.getConfidence());
                s.setSource(p.getSource());
                seriesMapper.insert(s);
            }

            List<StressPrecheck> prechecks = predictPreStress(task, outcome);
            task.setProgress(80);
            taskMapper.updateById(task);

            String riskLevel = planBuilder.highestLevel(prechecks);
            List<ForecastPlan> plans = planBuilder.build(taskId, task.getParcelId(), prechecks, riskLevel);
            for (ForecastPlan p : plans) {
                planMapper.insert(p);
            }

            Map<String, Object> summary = new LinkedHashMap<>();
            summary.put("anchor", anchor.toString());
            summary.put("preStressLevel", riskLevel);
            summary.put("riskTypes", planBuilder.riskTypes(prechecks));
            summary.put("pointCount", outcome.allPoints().size());
            summary.put("degrade", outcome.isDegrade());
            summary.put("weatherSource", outcome.isDegrade() ? "LOCAL_TREND" : "WEATHER_API");

            task.setStatus("DONE");
            task.setProgress(100);
            task.setConfidenceLevel(outcome.getConfidenceLevel());
            task.setDegradeMode(outcome.isDegrade() ? 1 : 0);
            task.setResultJson(objectMapper.writeValueAsString(summary));
            task.setFinishedAt(LocalDateTime.now());
            taskMapper.updateById(task);

            publish(task, riskLevel, prechecks);
            log.info("推演完成 taskNo={}, level={}, points={}", task.getTaskNo(), riskLevel,
                    outcome.allPoints().size());
        } catch (Exception e) {
            log.error("推演任务失败 taskNo={}, err={}", task.getTaskNo(), e.getMessage(), e);
            fail(task, e.getMessage());
        } finally {
            if (acquired) {
                gate.release();
            }
        }
    }

    private List<StressPrecheck> predictPreStress(ForecastTask task, ForecastOutcome outcome) {
        List<StressPrecheck> list = new ArrayList<>();
        try {
            List<Map<String, Object>> points = new ArrayList<>();
            for (ForecastPoint p : outcome.allPoints()) {
                Map<String, Object> point = new LinkedHashMap<>();
                point.put("metricCode", p.getMetricCode());
                point.put("time", p.getTime().toString());
                point.put("value", p.getValue());
                points.add(point);
            }
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("parcelId", task.getParcelId());
            body.put("scenario", task.getScenario());
            body.put("points", points);
            ApiResponse<Map<String, Object>> resp = stressClient.predict(body);
            if (resp == null || resp.getData() == null) {
                return list;
            }
            JsonNode data = objectMapper.valueToTree(resp.getData());
            JsonNode windows = data.path("windows");
            for (JsonNode w : windows) {
                StressPrecheck p = new StressPrecheck();
                p.setTaskId(task.getId());
                p.setStressType(w.path("stressType").asText());
                p.setStressLevel(w.path("stressLevel").asText("NONE"));
                p.setProbability(w.hasNonNull("probability") ? w.get("probability").decimalValue() : BigDecimal.ZERO);
                p.setWindowStart(parse(w.path("start").asText(null)));
                p.setWindowEnd(parse(w.path("end").asText(null)));
                p.setRootCause(w.path("rootCause").asText(null));
                precheckMapper.insert(p);
                list.add(p);
            }
        } catch (Exception e) {
            log.warn("预胁迫推演协同失败 taskNo={}, err={}", task.getTaskNo(), e.getMessage());
        }
        return list;
    }

    private void publish(ForecastTask task, String riskLevel, List<StressPrecheck> prechecks) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("taskNo", task.getTaskNo());
        payload.put("parcelId", task.getParcelId());
        payload.put("horizonHours", task.getHorizonHours());
        payload.put("preStressLevel", riskLevel);
        payload.put("riskTypes", planBuilder.riskTypes(prechecks));
        eventPublisher.publish(EventTypes.FORECAST_COMPLETED, payload);

        if (ForecastAssembler.severity(riskLevel) < 2) {
            return;
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("farmId", task.getParcelId());
        body.put("metric", "环境推演风险");
        body.put("value", prechecks.isEmpty() ? 0 : prechecks.get(0).getProbability());
        body.put("level", ForecastAssembler.severity(riskLevel) >= 3 ? 3 : 2);
        body.put("status", 0);
        body.put("content", String.format("未来 %d 小时推演存在%s级胁迫窗口，建议提前执行调控预案（任务 %s）",
                task.getHorizonHours(), riskLevel, task.getTaskNo()));
        try {
            alertClient.create(body);
        } catch (Exception e) {
            log.warn("风险预告推送降级 taskNo={}, err={}", task.getTaskNo(), e.getMessage());
        }
    }

    private void fail(ForecastTask task, String message) {
        task.setStatus("FAILED");
        task.setErrorMsg(message == null ? "推演失败" : message.substring(0, Math.min(240, message.length())));
        task.setFinishedAt(LocalDateTime.now());
        taskMapper.updateById(task);
    }

    private LocalDateTime latestAnchor(Long parcelId) {
        try {
            ApiResponse<List<EnvMetricDTO>> resp = resourceClient.latest(parcelId);
            if (resp != null && resp.getData() != null) {
                return resp.getData().stream().map(EnvMetricDTO::getCollectTime).filter(t -> t != null)
                        .max(LocalDateTime::compareTo).orElse(LocalDateTime.now());
            }
        } catch (Exception e) {
            log.warn("推演锚点降级 parcelId={}, err={}", parcelId, e.getMessage());
        }
        return LocalDateTime.now();
    }

    private List<SamplePoint> history(Long parcelId, LocalDateTime anchor) {
        List<SamplePoint> list = new ArrayList<>();
        try {
            ApiResponse<PageResult<EnvMetricDTO>> resp = resourceClient.page(parcelId,
                    anchor.minusHours(properties.getHistoryHours()).format(TS), anchor.plusMinutes(1).format(TS),
                    1, 500, "collectTime,asc");
            if (resp == null || resp.getData() == null || resp.getData().getRecords() == null) {
                return list;
            }
            for (EnvMetricDTO d : resp.getData().getRecords()) {
                if (d.getMetricCode() != null && d.getCollectTime() != null && d.getValue() != null) {
                    list.add(new SamplePoint(d.getMetricCode(), d.getCollectTime(), d.getValue()));
                }
            }
        } catch (Exception e) {
            log.warn("推演历史时序拉取失败 parcelId={}, err={}", parcelId, e.getMessage());
        }
        return list;
    }

    private boolean isGreenhouse(Long parcelId) {
        try {
            Map<String, Object> data = farmClient.get(parcelId).getData();
            Object farmType = data == null ? null : data.get("farmType");
            return farmType != null && "2".equals(String.valueOf(farmType));
        } catch (Exception e) {
            return true;
        }
    }

    private LocalDateTime parse(String text) {
        if (text == null || text.isEmpty()) {
            return null;
        }
        try {
            return LocalDateTime.parse(text.replace(' ', 'T'));
        } catch (Exception e) {
            return null;
        }
    }
}
