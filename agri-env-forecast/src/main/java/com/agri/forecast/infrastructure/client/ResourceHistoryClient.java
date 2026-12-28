package com.agri.forecast.infrastructure.client;

import com.agri.contracts.common.ApiResponse;
import com.agri.contracts.common.PageResult;
import com.agri.contracts.dto.EnvMetricDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * 远程读取 agri-resource 长周期历史传感时序
 */
@FeignClient(name = "agri-resource", fallbackFactory = ForecastFallbacks.ResourceHistory.class)
public interface ResourceHistoryClient {

    @GetMapping("/api/v1/env-metrics")
    ApiResponse<PageResult<EnvMetricDTO>> page(@RequestParam("parcelId") Long parcelId,
                                               @RequestParam(value = "startTime", required = false) String startTime,
                                               @RequestParam(value = "endTime", required = false) String endTime,
                                               @RequestParam("page") int page,
                                               @RequestParam("size") int size,
                                               @RequestParam("sort") String sort);

    @GetMapping("/api/v1/env-metrics/latest")
    ApiResponse<List<EnvMetricDTO>> latest(@RequestParam("parcelId") Long parcelId);
}
