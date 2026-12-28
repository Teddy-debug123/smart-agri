package com.agri.forecast.application;

import com.agri.common.result.R;
import com.agri.contracts.common.ErrorCode;
import com.agri.contracts.event.EventTypes;
import com.agri.contracts.exception.ApiException;
import com.agri.forecast.domain.model.ForecastPlan;
import com.agri.forecast.domain.model.ForecastTask;
import com.agri.forecast.infrastructure.client.DeviceControlClient;
import com.agri.forecast.infrastructure.mq.ForecastEventPublisher;
import com.agri.forecast.infrastructure.persistence.mapper.ForecastPlanMapper;
import com.agri.forecast.infrastructure.persistence.mapper.ForecastTaskMapper;
import com.agri.forecast.interfaces.dto.TaskVO;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 调控预案服务：预览、人工确认下发至 agri-device 自动调度
 */
@Slf4j
@Service
public class ForecastPlanService {

    private final ForecastPlanMapper planMapper;
    private final ForecastTaskMapper taskMapper;
    private final DeviceControlClient deviceClient;
    private final ForecastEventPublisher eventPublisher;
    private final ObjectMapper objectMapper;

    public ForecastPlanService(ForecastPlanMapper planMapper, ForecastTaskMapper taskMapper,
                               DeviceControlClient deviceClient, ForecastEventPublisher eventPublisher,
                               ObjectMapper objectMapper) {
        this.planMapper = planMapper;
        this.taskMapper = taskMapper;
        this.deviceClient = deviceClient;
        this.eventPublisher = eventPublisher;
        this.objectMapper = objectMapper;
    }

    /**
     * 预案预览：仅标记状态，返回动作明细供前端确认
     */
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

    /**
     * 预案下发：调用 agri-device 执行自动调度，并记录下发状态
     */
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
