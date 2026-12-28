package com.agri.resource.interfaces.rest;

import com.agri.contracts.common.ApiResponse;
import com.agri.contracts.common.PageQuery;
import com.agri.contracts.common.PageResult;
import com.agri.contracts.dto.ParcelBaselineDTO;
import com.agri.contracts.dto.ParcelDTO;
import com.agri.contracts.dto.SuitabilityBindingDTO;
import com.agri.resource.application.ParcelCommandService;
import com.agri.resource.application.ParcelQueryService;
import com.agri.resource.infrastructure.config.SentinelGuard;
import com.agri.resource.interfaces.dto.ParcelCreateRequest;
import com.agri.resource.interfaces.dto.ParcelUpdateRequest;
import com.agri.resource.interfaces.dto.SnapshotDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.List;

/**
 * 地块台账 REST 接口：CQRS 命令/查询分离
 */
@Validated
@RestController
@Tag(name = "地块台账", description = "地块资源主数据：增删改查、基线、快照、适宜性绑定")
@RequestMapping("/api/v1/parcels")
public class ParcelController {

    private final ParcelCommandService commandService;
    private final ParcelQueryService queryService;
    private final SentinelGuard sentinelGuard;

    public ParcelController(ParcelCommandService commandService, ParcelQueryService queryService,
                            SentinelGuard sentinelGuard) {
        this.commandService = commandService;
        this.queryService = queryService;
        this.sentinelGuard = sentinelGuard;
    }

    @PostMapping
    @Operation(summary = "新增地块台账（命令）")
    public ApiResponse<ParcelDTO> create(@Valid @RequestBody ParcelCreateRequest req) {
        return ApiResponse.ok(sentinelGuard.guard("resourceParcelCommand", () -> commandService.create(req)));
    }

    @PutMapping("/{id}")
    @Operation(summary = "更新地块台账（命令，带版本乐观锁）")
    public ApiResponse<ParcelDTO> update(@PathVariable("id") Long id, @RequestBody ParcelUpdateRequest req) {
        return ApiResponse.ok(sentinelGuard.guard("resourceParcelCommand", () -> commandService.update(id, req)));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "逻辑删除地块台账（命令）")
    public ApiResponse<Void> delete(@PathVariable("id") Long id,
                                    @RequestParam(value = "version", required = false) Integer version) {
        sentinelGuard.guard("resourceParcelCommand", () -> commandService.delete(id, version));
        return ApiResponse.ok();
    }

    @GetMapping
    @Operation(summary = "分页查询地块台账（查询：page/size/sort/keyword + 过滤条件）")
    public ApiResponse<PageResult<ParcelDTO>> list(
            PageQuery query,
            @Parameter(description = "作物类型") @RequestParam(value = "cropType", required = false) String cropType,
            @Parameter(description = "1-大田 2-大棚 3-果园") @RequestParam(value = "farmType", required = false) Integer farmType,
            @Parameter(description = "1-启用 0-停用") @RequestParam(value = "status", required = false) Integer status,
            @Parameter(description = "土壤类型") @RequestParam(value = "soilType", required = false) String soilType) {
        return ApiResponse.ok(queryService.page(query, null, cropType, farmType, status, soilType));
    }

    @GetMapping("/{id}")
    @Operation(summary = "按ID查询地块详情")
    public ApiResponse<ParcelDTO> get(@PathVariable("id") Long id) {
        return ApiResponse.ok(queryService.getById(id));
    }

    @GetMapping("/{id}/baseline")
    @Operation(summary = "查询地块资源基线（生成快照并返回聚合数据）")
    public ApiResponse<ParcelBaselineDTO> baseline(@PathVariable("id") Long id) {
        return ApiResponse.ok(sentinelGuard.guard("internalBaseline", () -> queryService.getBaseline(id)));
    }

    @GetMapping("/{id}/snapshots")
    @Operation(summary = "查询地块资源快照列表")
    public ApiResponse<List<SnapshotDTO>> snapshots(@PathVariable("id") Long id,
                                                    @RequestParam(value = "limit", defaultValue = "20") Integer limit) {
        return ApiResponse.ok(queryService.listSnapshots(id, limit));
    }

    @PostMapping("/{id}/snapshots")
    @Operation(summary = "手动生成地块资源快照（命令）")
    public ApiResponse<SnapshotDTO> createSnapshot(@PathVariable("id") Long id) {
        return ApiResponse.ok(commandService.createSnapshot(id));
    }

    @GetMapping("/{id}/suitability")
    @Operation(summary = "查询地块适宜性评估关联绑定结果")
    public ApiResponse<SuitabilityBindingDTO> suitability(@PathVariable("id") Long id) {
        return ApiResponse.ok(queryService.getBinding(id));
    }
}
