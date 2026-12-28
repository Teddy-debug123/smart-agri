package com.agri.resource.interfaces.rest;

import com.agri.contracts.common.ApiResponse;
import com.agri.contracts.dto.ParcelBaselineDTO;
import com.agri.contracts.dto.SuitabilityBindingDTO;
import com.agri.resource.application.ResourceBaselineService;
import com.agri.resource.application.SuitabilityBindingService;
import com.agri.resource.infrastructure.config.SentinelGuard;
import com.agri.resource.infrastructure.persistence.mapper.StressBindingMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.MDC;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 服务间内部接口（不暴露到网关）：供 agri-suitability / agri-stress Feign 拉取基线与回写结果
 */
@RestController
@Tag(name = "内部协作接口", description = "供 agri-suitability / agri-stress 拉取资源基线与回写绑定（网关不暴露）")
@RequestMapping("/api/v1/internal")
public class InternalResourceController {

    private final ResourceBaselineService baselineService;
    private final SuitabilityBindingService bindingService;
    private final StressBindingMapper stressBindingMapper;
    private final SentinelGuard sentinelGuard;

    public InternalResourceController(ResourceBaselineService baselineService,
                                      SuitabilityBindingService bindingService,
                                      StressBindingMapper stressBindingMapper, SentinelGuard sentinelGuard) {
        this.baselineService = baselineService;
        this.bindingService = bindingService;
        this.stressBindingMapper = stressBindingMapper;
        this.sentinelGuard = sentinelGuard;
    }

    @GetMapping("/parcels/{id}/baseline")
    @Operation(summary = "内部：获取地块资源基线（固化快照）")
    public ApiResponse<ParcelBaselineDTO> baseline(@PathVariable("id") Long id) {
        return ApiResponse.ok(sentinelGuard.guard("internalBaseline", () -> baselineService.getBaselineWithSnapshot(id)));
    }

    @PostMapping("/parcels/{id}/suitability-binding")
    @Operation(summary = "内部：接收适宜性评估结果回写绑定")
    public ApiResponse<SuitabilityBindingDTO> bind(@PathVariable("id") Long id,
                                                   @RequestBody SuitabilityBindingDTO dto) {
        dto.setParcelId(id);
        return ApiResponse.ok(bindingService.upsertBinding(dto, "FEIGN", MDC.get("traceId")));
    }

    @PostMapping("/parcels/{id}/stress-binding")
    @Operation(summary = "内部：接收胁迫事件快照回写，绑定原始时序主键区间")
    public ApiResponse<Map<String, Object>> bindStress(@PathVariable("id") Long id,
                                                       @RequestBody Map<String, Object> body) {
        stressBindingMapper.upsert(id, str(body.get("diagnosisNo")), str(body.get("stressLevel")),
                str(body.get("windowStart")), str(body.get("windowEnd")),
                num(body.get("metricIdStart")), num(body.get("metricIdEnd")), intNum(body.get("sampleCount")));
        Map<String, Object> result = new LinkedHashMap<>(stressBindingMapper.latest(id));
        return ApiResponse.ok(result);
    }

    @GetMapping("/parcels/{id}/stress-binding")
    @Operation(summary = "内部：查询地块最近一次胁迫快照绑定")
    public ApiResponse<Map<String, Object>> latestStressBinding(@PathVariable("id") Long id) {
        return ApiResponse.ok(stressBindingMapper.latest(id));
    }

    private String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private Long num(Object value) {
        if (value == null || String.valueOf(value).isEmpty()) {
            return null;
        }
        return Long.valueOf(String.valueOf(value));
    }

    private Integer intNum(Object value) {
        Long v = num(value);
        return v == null ? 0 : v.intValue();
    }
}
