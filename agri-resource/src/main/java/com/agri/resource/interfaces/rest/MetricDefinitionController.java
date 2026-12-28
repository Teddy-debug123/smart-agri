package com.agri.resource.interfaces.rest;

import com.agri.contracts.common.ApiResponse;
import com.agri.contracts.dto.MetricDefinitionDTO;
import com.agri.resource.application.MetadataQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 指标元数据定义接口
 */
@RestController
@Tag(name = "指标元数据", description = "统一指标口径与有效范围")
@RequestMapping("/api/v1/metric-definitions")
public class MetricDefinitionController {

    private final MetadataQueryService queryService;

    public MetricDefinitionController(MetadataQueryService queryService) {
        this.queryService = queryService;
    }

    @GetMapping
    @Operation(summary = "查询全部启用的指标定义")
    public ApiResponse<List<MetricDefinitionDTO>> list() {
        return ApiResponse.ok(queryService.listMetricDefinitions());
    }
}
