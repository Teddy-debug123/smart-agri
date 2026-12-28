package com.agri.resource.interfaces.rest;

import com.agri.contracts.common.ApiResponse;
import com.agri.contracts.common.ErrorCode;
import com.agri.contracts.common.PageQuery;
import com.agri.contracts.common.PageResult;
import com.agri.contracts.dto.EnvMetricDTO;
import com.agri.contracts.dto.MetricStatDTO;
import com.agri.contracts.exception.ApiException;
import com.agri.resource.application.EnvMetricCommandService;
import com.agri.resource.application.EnvMetricQueryService;
import com.agri.resource.infrastructure.config.SentinelGuard;
import com.agri.resource.interfaces.dto.EnvMetricReportRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 环境指标 REST 接口：上报（命令）与查询统计（查询）
 */
@RestController
@Tag(name = "环境指标", description = "传感器/人工环境指标上报、分页查询、最新值与统计")
@RequestMapping("/api/v1/env-metrics")
public class EnvMetricController {

    private final EnvMetricCommandService commandService;
    private final EnvMetricQueryService queryService;
    private final SentinelGuard sentinelGuard;

    public EnvMetricController(EnvMetricCommandService commandService, EnvMetricQueryService queryService,
                               SentinelGuard sentinelGuard) {
        this.commandService = commandService;
        this.queryService = queryService;
        this.sentinelGuard = sentinelGuard;
    }

    @PostMapping("/report")
    @Operation(summary = "上报环境指标（命令：校验+幂等+发布事件）")
    public ApiResponse<EnvMetricDTO> report(@Valid @RequestBody EnvMetricReportRequest req) {
        return ApiResponse.ok(sentinelGuard.guard("resourceEnvReport", () -> commandService.report(req)));
    }

    @GetMapping
    @Operation(summary = "分页查询环境指标（支持 parcelId/metric/deviceNo/时间范围过滤与排序）")
    public ApiResponse<PageResult<EnvMetricDTO>> list(
            PageQuery query,
            @RequestParam(value = "parcelId", required = false) Long parcelId,
            @RequestParam(value = "farmId", required = false) Long farmId,
            @RequestParam(value = "metric", required = false) String metric,
            @RequestParam(value = "deviceNo", required = false) String deviceNo,
            @RequestParam(value = "startTime", required = false) String startTime,
            @RequestParam(value = "endTime", required = false) String endTime) {
        LocalDateTime start = parseTime(startTime);
        LocalDateTime end = parseTime(endTime);
        return ApiResponse.ok(queryService.page(query, parcelId, farmId, metric, deviceNo, start, end));
    }

    @GetMapping("/latest")
    @Operation(summary = "查询地块各指标最新值")
    public ApiResponse<List<EnvMetricDTO>> latest(@RequestParam("parcelId") Long parcelId) {
        return ApiResponse.ok(queryService.latest(parcelId));
    }

    @GetMapping("/stats/daily")
    @Operation(summary = "查询某指标近 N 天日均曲线")
    public ApiResponse<List<Map<String, Object>>> daily(@RequestParam("parcelId") Long parcelId,
                                                        @RequestParam("metric") String metric,
                                                        @RequestParam(value = "days", defaultValue = "7") Integer days) {
        return ApiResponse.ok(queryService.dailyAvg(parcelId, metric, days));
    }

    @GetMapping("/stats/summary")
    @Operation(summary = "查询地块各指标统计汇总")
    public ApiResponse<List<MetricStatDTO>> summary(@RequestParam("parcelId") Long parcelId) {
        return ApiResponse.ok(queryService.statsSummary(parcelId));
    }

    private LocalDateTime parseTime(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        try {
            String normalized = value.trim().replace(' ', 'T');
            return LocalDateTime.parse(normalized);
        } catch (Exception e) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "时间格式错误，应为 yyyy-MM-dd HH:mm:ss 或 ISO 格式：" + value);
        }
    }
}
