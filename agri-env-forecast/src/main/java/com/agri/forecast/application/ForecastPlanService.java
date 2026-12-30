package com.agri.forecast.application;

import com.agri.common.result.R;
import com.agri.contracts.common.ErrorCode;
import com.agri.contracts.event.EventTypes;
import com.agri.contracts.exception.ApiException;
import com.agri.forecast.domain.model.ForecastPlan;
import com.agri.forecast.domain.model.ForecastTask;
import com.agri.forecast.infrastructure.client.DeviceControlClient;
import com.agri.forecast.infrastructure.client.UserTaskClient;
import com.agri.forecast.infrastructure.mq.ForecastEventPublisher;
import com.agri.forecast.infrastructure.persistence.mapper.ForecastPlanMapper;
import com.agri.forecast.infrastructure.persistence.mapper.ForecastTaskMapper;
import com.agri.forecast.interfaces.dto.TaskVO;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class ForecastPlanService {

    private final ForecastPlanMapper planMapper;
    private final ForecastTaskMapper taskMapper;
    private final DeviceControlClient deviceClient;
    private final UserTaskClient userTaskClient;
    private final ForecastEventPublisher eventPublisher;
    private final ObjectMapper objectMapper;

    public ForecastPlanService(ForecastPlanMapper planMapper, ForecastTaskMapper taskMapper,
                               DeviceControlClient deviceClient, UserTaskClient userTaskClient,
                               ForecastEventPublisher eventPublisher,
                               ObjectMapper objectMapper) {
        this.planMapper = planMapper;
        this.taskMapper = taskMapper;
        this.deviceClient = deviceClient;
        this.userTaskClient = userTaskClient;
        this.eventPublisher = eventPublisher;
        this.objectMapper = objectMapper;
    }

    public Map<String, Object> preview(Long planId) {
        ForecastPlan plan = load(planId);
        if ("DRAFT".equals(plan.getStatus())) {
            plan.setStatus("PREVIEWED");
            planMapper.updateById(plan);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("plan", ForecastAssembler.toPlanVO(plan));
        result.put("actions", parseActions(plan.getActionsJson()));
        result.put("expectedEffect", plan.getExpectedEffect());
        return result;
    }

    public Map<String, Object> apply(Long planId) {
        ForecastPlan plan = load(planId);
        ForecastTask task = taskMapper.selectById(plan.getTaskId());
        List<Map<String, Object>> actions = parseActions(plan.getActionsJson());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("farmId", plan.getParcelId());
        body.put("actions", actions);
        body.put("note", plan.getTitle());
        body.put("taskNo", task == null ? null : task.getTaskNo());
        Map<String, Object> result = new LinkedHashMap<>();
        try {
            R<Map<String, Object>> resp = deviceClient.dispatch(body);
            boolean ok = resp != null && resp.getCode() != null && resp.getCode() == 200;
            if (ok) {
                plan.setStatus("APPLIED");
                plan.setAppliedAt(LocalDateTime.now());
                planMapper.updateById(plan);
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("planId", plan.getId());
                payload.put("taskNo", task == null ? null : task.getTaskNo());
                payload.put("parcelId", plan.getParcelId());
                payload.put("planType", plan.getPlanType());
                payload.put("actions", actions);
                eventPublisher.publish(EventTypes.FORECAST_PLAN_APPLIED, payload);
                result.put("taskCreated", createFarmTask(plan));
            }
            result.put("success", ok);
            result.put("message", ok ? "预案已下发至设备执行" : resp == null ? "下发失败" : resp.getMsg());
            result.put("deviceResult", resp == null ? null : resp.getData());
        } catch (Exception e) {
            log.warn("预案下发异常 planId={}, err={}", planId, e.getMessage());
            result.put("success", false);
            result.put("message", "下发异常：" + e.getMessage());
        }
        result.put("status", plan.getStatus());
        return result;
    }

    private boolean createFarmTask(ForecastPlan plan) {
        Long userId = currentUserId();
        if (userId == null) {
            log.warn("预案 {} 下发后未取得登录用户，跳过农事任务生成", plan.getId());
            return false;
        }
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("userId", userId);
            body.put("farmId", plan.getParcelId());
            body.put("sourceService", "agri-env-forecast");
            body.put("sourceNo", "PLAN" + plan.getId());
            body.put("title", "调控预案执行 · " + (plan.getTitle() == null ? "地块" + plan.getParcelId() : plan.getTitle()));
            body.put("content", plan.getActionsJson());
            body.put("urgency", "TODAY");
            R<Map<String, Object>> resp = userTaskClient.createTask(body);
            boolean ok = resp != null && resp.getCode() != null && resp.getCode() == 200;
            if (!ok) {
                log.warn("预案 {} 农事任务生成失败：{}", plan.getId(), resp == null ? "空响应" : resp.getMsg());
            }
            return ok;
        } catch (Exception e) {
            log.warn("预案 {} 农事任务生成异常：{}", plan.getId(), e.getMessage());
            return false;
        }
    }

    private Long currentUserId() {
        try {
            ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs == null) {
                return null;
            }
            String header = attrs.getRequest().getHeader("X-User-Id");
            if (header == null || header.trim().isEmpty()) {
                return null;
            }
            return Long.valueOf(header.trim());
        } catch (Exception e) {
            return null;
        }
    }

    private ForecastPlan load(Long planId) {
        ForecastPlan plan = planMapper.selectById(planId);
        if (plan == null) {
            throw new ApiException(ErrorCode.NOT_FOUND, "预案不存在：" + planId);
        }
        return plan;
    }

    private List<Map<String, Object>> parseActions(String json) {
        if (json == null || json.isEmpty()) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<Map<String, Object>>>() {
            });
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }
}
