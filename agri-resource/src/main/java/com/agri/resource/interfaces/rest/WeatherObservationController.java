package com.agri.resource.interfaces.rest;

import com.agri.contracts.common.ApiResponse;
import com.agri.contracts.common.PageQuery;
import com.agri.contracts.common.PageResult;
import com.agri.contracts.dto.WeatherObservationDTO;
import com.agri.resource.application.MetadataQueryService;
import com.agri.resource.application.WeatherCommandService;
import com.agri.resource.interfaces.dto.WeatherObservationRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

/**
 * 气象环境基础元数据接口
 */
@RestController
@Tag(name = "气象元数据", description = "气象观测数据采集与查询")
@RequestMapping("/api/v1/weather-observations")
public class WeatherObservationController {

    private final WeatherCommandService commandService;
    private final MetadataQueryService queryService;

    public WeatherObservationController(WeatherCommandService commandService, MetadataQueryService queryService) {
        this.commandService = commandService;
        this.queryService = queryService;
    }

    @PostMapping
    @Operation(summary = "新增气象观测记录（命令）")
    public ApiResponse<WeatherObservationDTO> create(@Valid @RequestBody WeatherObservationRequest req) {
        return ApiResponse.ok(commandService.create(req));
    }

    @GetMapping
    @Operation(summary = "分页查询气象观测记录（支持 parcelId 过滤、排序）")
    public ApiResponse<PageResult<WeatherObservationDTO>> list(PageQuery query,
                                                               @RequestParam(value = "parcelId", required = false) Long parcelId) {
        return ApiResponse.ok(queryService.pageWeather(parcelId, query));
    }
}
