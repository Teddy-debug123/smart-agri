package com.agri.suitability.interfaces.rest;

import com.agri.contracts.common.ApiResponse;
import com.agri.contracts.common.PageQuery;
import com.agri.contracts.common.PageResult;
import com.agri.contracts.dto.AssessmentDTO;
import com.agri.contracts.dto.AssessmentSummaryDTO;
import com.agri.contracts.dto.CropProfileDTO;
import com.agri.contracts.dto.RiskWarningDTO;
import com.agri.contracts.dto.ZoningAdviceDTO;
import com.agri.suitability.application.AssessmentCommandService;
import com.agri.suitability.application.AssessmentQueryService;
import com.agri.suitability.infrastructure.config.SentinelGuard;
import com.agri.suitability.interfaces.dto.AssessRequest;
import com.agri.suitability.interfaces.dto.BatchAssessRequest;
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
import java.util.ArrayList;
import java.util.List;

/**
 * 农业适宜性评估 REST 接口：命令（触发评估）与查询（结果/区划/风险/统计）分离
 */
@Validated
@RestController
@Tag(name = "适宜性评估", description = "作物适宜性评分、种植区划研判、风险预警")
@RequestMapping("/api/v1/suitability")
public class AssessmentController {

    private final AssessmentCommandService commandService;
    private final AssessmentQueryService queryService;
    private final SentinelGuard sentinelGuard;

    public AssessmentController(AssessmentCommandService commandService, AssessmentQueryService queryService,
                                SentinelGuard sentinelGuard) {
        this.commandService = commandService;
        this.queryService = queryService;
        this.sentinelGuard = sentinelGuard;
    }

    @PostMapping("/assessments")
    @Operation(summary = "触发单地块适宜性评估（命令，支持 Idempotency-Key 幂等）")
    public ApiResponse<AssessmentDTO> assess(
            @Valid @RequestBody AssessRequest req,
            @Parameter(description = "幂等键，相同键重复请求返回首次结果")
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        boolean force = Boolean.TRUE.equals(req.getForce());
        AssessmentDTO dto = sentinelGuard.guard("suitabilityAssess",
                () -> commandService.evaluateIdempotent(req.getParcelId(), req.getCropName(), "MANUAL", force, idempotencyKey));
        return ApiResponse.ok(dto);
    }

    @PostMapping("/assessments/batch")
    @Operation(summary = "批量触发地块适宜性评估（命令）")
    public ApiResponse<List<AssessmentDTO>> assessBatch(@Valid @RequestBody BatchAssessRequest req) {
        boolean force = Boolean.TRUE.equals(req.getForce());
        List<AssessmentDTO> results = sentinelGuard.guard("suitabilityAssess", () -> {
            List<AssessmentDTO> list = new ArrayList<>();
            for (Long parcelId : req.getParcelIds()) {
                try {
                    list.add(commandService.evaluate(parcelId, req.getCropName(), "BATCH", force, null));
                } catch (Exception e) {
                    // 单个地块失败不影响其余地块
                    org.slf4j.LoggerFactory.getLogger(AssessmentController.class)
                            .warn("批量评估单地块失败 parcelId={}, err={}", parcelId, e.getMessage());
                }
            }
            return list;
        });
        return ApiResponse.ok(results);
    }

    @GetMapping("/assessments")
    @Operation(summary = "分页查询评估记录（支持 parcelId/grade/riskLevel/cropName 过滤与排序）")
    public ApiResponse<PageResult<AssessmentDTO>> page(
            PageQuery query,
            @RequestParam(value = "parcelId", required = false) Long parcelId,
            @RequestParam(value = "grade", required = false) String grade,
            @RequestParam(value = "riskLevel", required = false) String riskLevel,
            @RequestParam(value = "cropName", required = false) String cropName) {
        return ApiResponse.ok(queryService.page(query, parcelId, grade, riskLevel, cropName));
    }

    @GetMapping("/assessments/{id}")
    @Operation(summary = "查询评估详情（含维度得分、作物排名、风险明细）")
    public ApiResponse<AssessmentDTO> detail(@PathVariable("id") Long id) {
        return ApiResponse.ok(queryService.getById(id));
    }

    @GetMapping("/parcels/{parcelId}/latest")
    @Operation(summary = "查询地块最新一次评估结果")
    public ApiResponse<AssessmentDTO> latest(@PathVariable("parcelId") Long parcelId) {
        return ApiResponse.ok(queryService.latestByParcel(parcelId));
    }

    @GetMapping("/parcels/{parcelId}/zoning")
    @Operation(summary = "查询地块种植区划研判建议")
    public ApiResponse<ZoningAdviceDTO> zoning(@PathVariable("parcelId") Long parcelId) {
        return ApiResponse.ok(queryService.zoning(parcelId));
    }

    @GetMapping("/parcels/{parcelId}/risks")
    @Operation(summary = "查询地块最新评估的风险预警列表")
    public ApiResponse<List<RiskWarningDTO>> risks(@PathVariable("parcelId") Long parcelId) {
        return ApiResponse.ok(queryService.risksByParcel(parcelId));
    }

    @GetMapping("/crops")
    @Operation(summary = "查询作物适宜性参数知识库")
    public ApiResponse<List<CropProfileDTO>> crops() {
        return ApiResponse.ok(queryService.listCrops());
    }

    @GetMapping("/stats/overview")
    @Operation(summary = "评估统计概览（等级分布/风险分布/均分）")
    public ApiResponse<AssessmentSummaryDTO> overview() {
        return ApiResponse.ok(queryService.overview());
    }
}
