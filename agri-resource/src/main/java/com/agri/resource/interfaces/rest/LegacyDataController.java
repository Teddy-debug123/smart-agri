package com.agri.resource.interfaces.rest;

import com.agri.common.result.R;
import com.agri.contracts.dto.EnvMetricDTO;
import com.agri.resource.application.EnvMetricCommandService;
import com.agri.resource.application.EnvMetricQueryService;
import com.agri.resource.application.assembler.ResourceAssembler;
import com.agri.resource.infrastructure.config.SentinelGuard;
import com.agri.resource.interfaces.dto.EnvMetricReportRequest;
import com.agri.resource.interfaces.dto.LegacySensorDataDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.List;
import java.util.Map;

/**
 * 兼容原 agri-data 对外契约（/data/**），保证前端与 agri-alert 零改动
 */
@RestController
@Tag(name = "兼容接口", description = "兼容原 /data/** 契约，内部委托给新领域服务")
@RequestMapping("/data")
public class LegacyDataController {

    private final EnvMetricCommandService commandService;
    private final EnvMetricQueryService queryService;
    private final SentinelGuard sentinelGuard;

    public LegacyDataController(EnvMetricCommandService commandService, EnvMetricQueryService queryService,
                                SentinelGuard sentinelGuard) {
        this.commandService = commandService;
        this.queryService = queryService;
        this.sentinelGuard = sentinelGuard;
    }

    @PostMapping("/report")
    @Operation(summary = "兼容：设备上报数据")
    public R<LegacySensorDataDTO> report(@Valid @RequestBody EnvMetricReportRequest req) {
        EnvMetricDTO dto = sentinelGuard.guard("resourceEnvReport", () -> commandService.report(req));
        return R.ok(ResourceAssembler.toLegacyDTO(dto));
    }

    @GetMapping
    @Operation(summary = "兼容：按地块查询采集数据")
    public R<List<LegacySensorDataDTO>> list(@RequestParam("farmId") Long farmId,
                                             @RequestParam(value = "metric", required = false) String metric,
                                             @RequestParam(value = "limit", defaultValue = "50") Integer limit) {
        return R.ok(queryService.legacyList(farmId, metric, limit));
    }

    @GetMapping("/latest")
    @Operation(summary = "兼容：查询各指标最新值")
    public R<List<LegacySensorDataDTO>> latest(@RequestParam("farmId") Long farmId) {
        return R.ok(queryService.legacyLatest(farmId));
    }

    @GetMapping("/stats/daily")
    @Operation(summary = "兼容：近 N 天日均值")
    public R<List<Map<String, Object>>> daily(@RequestParam("farmId") Long farmId,
                                              @RequestParam("metric") String metric,
                                              @RequestParam(value = "days", defaultValue = "7") Integer days) {
        return R.ok(queryService.dailyAvg(farmId, metric, days));
    }

    @GetMapping("/stats/summary")
    @Operation(summary = "兼容：地块指标统计")
    public R<List<Map<String, Object>>> summary(@RequestParam("farmId") Long farmId) {
        return R.ok(queryService.legacySummary(farmId));
    }
}
