package com.agri.forecast.interfaces.rest;

import com.agri.contracts.common.ApiResponse;
import com.agri.contracts.common.PageQuery;
import com.agri.contracts.common.PageResult;
import com.agri.forecast.application.ForecastCommandService;
import com.agri.forecast.application.ForecastPlanService;
import com.agri.forecast.application.ForecastQueryService;
import com.agri.forecast.application.ForecastSimulateService;
import com.agri.forecast.application.ForecastTaskLauncher;
import com.agri.forecast.infrastructure.config.ForecastProperties;
import com.agri.forecast.infrastructure.config.SentinelGuard;
import com.agri.forecast.interfaces.dto.CreateTaskRequest;
import com.agri.forecast.interfaces.dto.SimulateRequest;
import com.agri.forecast.interfaces.dto.TaskVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 温室环境推演 REST 接口：任务命令与查询分离
 */
@Validated
@RestController
@Tag(name = "环境推演", description = "6/12/24h 环境推演、预胁迫窗口、调控预案、任务状态持久化")
@RequestMapping("/api/v1/forecast")
public class ForecastController {

    private final ForecastCommandService commandService;
    private final ForecastQueryService queryService;
    private final ForecastPlanService planService;
    private final ForecastTaskLauncher launcher;
    private final ForecastProperties properties;
    private final SentinelGuard sentinelGuard;
    private final ForecastSimulateService simulateService;

    public ForecastController(ForecastCommandService commandService, ForecastQueryService queryService,
                              ForecastPlanService planService, ForecastTaskLauncher launcher,
                              ForecastProperties properties, SentinelGuard sentinelGuard,
                              ForecastSimulateService simulateService) {
        this.commandService = commandService;
        this.queryService = queryService;
        this.planService = planService;
        this.launcher = launcher;
        this.properties = properties;
        this.sentinelGuard = sentinelGuard;
        this.simulateService = simulateService;
    }

    @PostMapping("/tasks")
    @Operation(summary = "创建推演任务（异步排队执行，返回任务号用于轮询）")
    public ApiResponse<TaskVO> create(@Valid @RequestBody CreateTaskRequest req) {
        TaskVO vo = sentinelGuard.guard("forecastCreate", () -> commandService.create(req));
        launcher.launch(vo.getId());
        return ApiResponse.ok(vo);
    }

    @GetMapping("/tasks")
    @Operation(summary = "分页查询推演任务")
    public ApiResponse<PageResult<TaskVO>> page(
            PageQuery query,
            @RequestParam(value = "parcelId", required = false) Long parcelId,
            @RequestParam(value = "status", required = false) String status) {
        return ApiResponse.ok(queryService.page(query, parcelId, status));
    }

    @GetMapping("/tasks/{id}")
    @Operation(summary = "查询推演任务详情（曲线 + 预胁迫窗口 + 预案）")
    public ApiResponse<TaskVO> detail(@PathVariable("id") Long id) {
        return ApiResponse.ok(queryService.detail(id));
    }

    @GetMapping("/tasks/{id}/plans")
    @Operation(summary = "查询任务下的三套调控预案")
    public ApiResponse<List<TaskVO.PlanVO>> plans(@PathVariable("id") Long id) {
        return ApiResponse.ok(queryService.plans(id));
    }

    @GetMapping("/parcels/{parcelId}/latest")
    @Operation(summary = "查询地块最近一次成功推演结果")
    public ApiResponse<TaskVO> latest(@PathVariable("parcelId") Long parcelId) {
        return ApiResponse.ok(queryService.latest(parcelId));
    }

    @PostMapping("/plans/{id}/preview")
    @Operation(summary = "预案预览（查看动作明细，不执行）")
    public ApiResponse<Map<String, Object>> preview(@PathVariable("id") Long id) {
        return ApiResponse.ok(planService.preview(id));
    }

    @PostMapping("/plans/{id}/apply")
    @Operation(summary = "预案人工确认下发至 agri-device 自动调度")
    public ApiResponse<Map<String, Object>> apply(
            @PathVariable("id") Long id,
            @Parameter(description = "操作人，仅用于审计") @RequestParam(value = "operator", required = false) String operator) {
        return ApiResponse.ok(planService.apply(id));
    }

    @GetMapping("/stats/overview")
    @Operation(summary = "推演任务统计概览")
    public ApiResponse<Map<String, Object>> overview() {
        return ApiResponse.ok(queryService.overview());
    }

    @PostMapping("/simulate")
    @Operation(summary = "沙盒推演：自定义地区/时间段/数值序列直接推演（不落库、不依赖真实设备）")
    public ApiResponse<Map<String, Object>> simulate(@Valid @RequestBody SimulateRequest req) {
        return ApiResponse.ok(simulateService.simulate(req));
    }

    @GetMapping("/config")
    @Operation(summary = "查询推演模型参数与置信度分段（Nacos 托管）")
    public ApiResponse<Map<String, Object>> config() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("historyHours", properties.getHistoryHours());
        map.put("stepMinutes", properties.getStepMinutes());
        map.put("maxConcurrency", properties.getMaxConcurrency());
        map.put("confidence", properties.getConfidence());
        map.put("weatherConfigured", properties.getWeather().getUrl() != null
                && !properties.getWeather().getUrl().isEmpty());
        map.put("autoRunEnabled", properties.isAutoRunEnabled());
        return ApiResponse.ok(map);
    }
}
