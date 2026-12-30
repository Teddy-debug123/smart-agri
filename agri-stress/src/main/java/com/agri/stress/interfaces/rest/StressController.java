package com.agri.stress.interfaces.rest;

import com.agri.contracts.common.ApiResponse;
import com.agri.contracts.common.PageQuery;
import com.agri.contracts.common.PageResult;
import com.agri.stress.application.AdhocDiagnosisService;
import com.agri.stress.application.StressCommandService;
import com.agri.stress.application.StressPrescriptionService;
import com.agri.stress.application.StressQueryService;
import com.agri.stress.domain.service.ToleranceCatalog;
import com.agri.stress.infrastructure.config.SentinelGuard;
import com.agri.stress.interfaces.dto.AdhocDiagnoseRequest;
import com.agri.stress.interfaces.dto.AdhocDiagnosisVO;
import com.agri.stress.interfaces.dto.DiagnoseRequest;
import com.agri.stress.interfaces.dto.DiagnosisVO;
import com.agri.stress.interfaces.dto.PredictRequest;
import com.agri.stress.interfaces.dto.PredictionVO;
import com.agri.stress.interfaces.dto.TimelineVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.List;
import java.util.Map;

@Validated
@RestController
@Tag(name = "胁迫诊断", description = "五类胁迫识别、累积胁迫、根因溯源、分级处方、预胁迫推演")
@RequestMapping("/api/v1/stress")
public class StressController {

    private final StressCommandService commandService;
    private final StressQueryService queryService;
    private final StressPrescriptionService prescriptionService;
    private final ToleranceCatalog toleranceCatalog;
    private final SentinelGuard sentinelGuard;
    private final AdhocDiagnosisService adhocService;

    public StressController(StressCommandService commandService, StressQueryService queryService,
                            StressPrescriptionService prescriptionService, ToleranceCatalog toleranceCatalog,
                            SentinelGuard sentinelGuard, AdhocDiagnosisService adhocService) {
        this.commandService = commandService;
        this.queryService = queryService;
        this.prescriptionService = prescriptionService;
        this.toleranceCatalog = toleranceCatalog;
        this.sentinelGuard = sentinelGuard;
        this.adhocService = adhocService;
    }

    @PostMapping("/diagnoses")
    @Operation(summary = "触发胁迫诊断（实时 REALTIME / 自定义区间回溯 RETRO）")
    public ApiResponse<DiagnosisVO> diagnose(@Valid @RequestBody DiagnoseRequest req) {
        return ApiResponse.ok(sentinelGuard.guard("stressDiagnose", () -> commandService.diagnose(req)));
    }

    @PostMapping("/predictions")
    @Operation(summary = "预胁迫推演（消费 agri-env-forecast 未来环境序列）")
    public ApiResponse<PredictionVO> predict(@Valid @RequestBody PredictRequest req) {
        return ApiResponse.ok(commandService.predict(req));
    }

    @PostMapping("/diagnose/adhoc")
    @Operation(summary = "沙盒诊断：自定义数值序列直接跑累积胁迫模型（不落库、不依赖真实设备）")
    public ApiResponse<AdhocDiagnosisVO> adhoc(@Valid @RequestBody AdhocDiagnoseRequest req) {
        return ApiResponse.ok(adhocService.diagnose(req));
    }

    @GetMapping("/diagnoses")
    @Operation(summary = "分页查询诊断记录")
    public ApiResponse<PageResult<DiagnosisVO>> page(
            PageQuery query,
            @RequestParam(value = "parcelId", required = false) Long parcelId,
            @RequestParam(value = "stressLevel", required = false) String stressLevel) {
        return ApiResponse.ok(queryService.page(query, parcelId, stressLevel));
    }

    @GetMapping("/diagnoses/{id}")
    @Operation(summary = "查询诊断详情（含单类胁迫事件与处方）")
    public ApiResponse<DiagnosisVO> detail(@PathVariable("id") Long id) {
        return ApiResponse.ok(queryService.detail(id));
    }

    @GetMapping("/parcels/{parcelId}/latest")
    @Operation(summary = "查询地块最新实时诊断结论")
    public ApiResponse<DiagnosisVO> latest(@PathVariable("parcelId") Long parcelId) {
        return ApiResponse.ok(queryService.latest(parcelId));
    }

    @GetMapping("/parcels/{parcelId}/timeline")
    @Operation(summary = "查询时序画布数据（多通道曲线 + 胁迫色带 + 生效阈值）")
    public ApiResponse<TimelineVO> timeline(@PathVariable("parcelId") Long parcelId,
                                           @RequestParam(value = "hours", defaultValue = "24") int hours) {
        return ApiResponse.ok(queryService.timeline(parcelId, hours));
    }

    @GetMapping("/parcels/{parcelId}/prescriptions")
    @Operation(summary = "查询地块农事处置处方")
    public ApiResponse<List<DiagnosisVO.PrescriptionVO>> prescriptions(@PathVariable("parcelId") Long parcelId) {
        return ApiResponse.ok(queryService.prescriptions(parcelId));
    }

    @PostMapping("/prescriptions/{id}/dispatch")
    @Operation(summary = "处方下发至 agri-user 生成农事任务")
    public ApiResponse<Map<String, Object>> dispatch(
            @PathVariable("id") Long id,
            @Parameter(description = "指派农户ID，缺省由 agri-user 依据当前登录身份判定")
            @RequestParam(value = "userId", required = false) Long userId,
            @Parameter(description = "网关注入的当前登录用户ID，未显式指定 userId 时使用")
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId) {
        Long assignTo = userId != null ? userId : parseUserId(headerUserId);
        return ApiResponse.ok(prescriptionService.dispatch(id, assignTo));
    }

    private Long parseUserId(String headerUserId) {
        if (headerUserId == null || headerUserId.trim().isEmpty()) {
            return null;
        }
        try {
            return Long.valueOf(headerUserId.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @GetMapping("/tolerances")
    @Operation(summary = "查询生效的作物耐受参数与模型开关（Nacos 托管）")
    public ApiResponse<Map<String, Object>> tolerances() {
        return ApiResponse.ok(toleranceCatalog.describe());
    }

    @GetMapping("/stats/overview")
    @Operation(summary = "诊断统计概览（等级分布/类型分布/累积指数/待下发处方）")
    public ApiResponse<Map<String, Object>> overview() {
        return ApiResponse.ok(queryService.overview());
    }
}
