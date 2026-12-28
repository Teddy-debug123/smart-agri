package com.agri.resource.interfaces.rest;

import com.agri.contracts.common.ApiResponse;
import com.agri.contracts.common.PageQuery;
import com.agri.contracts.common.PageResult;
import com.agri.contracts.dto.SoilProfileDTO;
import com.agri.resource.application.MetadataQueryService;
import com.agri.resource.application.SoilProfileCommandService;
import com.agri.resource.interfaces.dto.SoilProfileRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

/**
 * 土壤基础元数据接口
 */
@RestController
@Tag(name = "土壤元数据", description = "土壤理化指标采集与查询")
@RequestMapping("/api/v1/soil-profiles")
public class SoilProfileController {

    private final SoilProfileCommandService commandService;
    private final MetadataQueryService queryService;

    public SoilProfileController(SoilProfileCommandService commandService, MetadataQueryService queryService) {
        this.commandService = commandService;
        this.queryService = queryService;
    }

    @PostMapping
    @Operation(summary = "新增土壤采样记录（命令）")
    public ApiResponse<SoilProfileDTO> create(@Valid @RequestBody SoilProfileRequest req) {
        return ApiResponse.ok(commandService.create(req));
    }

    @PutMapping("/{id}")
    @Operation(summary = "更新土壤采样记录（命令）")
    public ApiResponse<SoilProfileDTO> update(@PathVariable("id") Long id, @RequestBody SoilProfileRequest req) {
        return ApiResponse.ok(commandService.update(id, req));
    }

    @GetMapping
    @Operation(summary = "分页查询土壤记录（支持 parcelId 过滤、排序）")
    public ApiResponse<PageResult<SoilProfileDTO>> list(PageQuery query,
                                                        @RequestParam(value = "parcelId", required = false) Long parcelId) {
        return ApiResponse.ok(queryService.pageSoil(parcelId, query));
    }

    @GetMapping("/{id}")
    @Operation(summary = "查询土壤记录详情")
    public ApiResponse<SoilProfileDTO> get(@PathVariable("id") Long id) {
        return ApiResponse.ok(queryService.getSoil(id));
    }
}
