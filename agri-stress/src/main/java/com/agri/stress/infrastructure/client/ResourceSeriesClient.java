package com.agri.stress.infrastructure.client;

import com.agri.contracts.common.ApiResponse;
import com.agri.contracts.common.PageResult;
import com.agri.contracts.dto.EnvMetricDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Map;

/**
 * 远程调用 agri-resource：读取实时/历史传感时序，回写胁迫事件快照绑定
 */
@FeignClient(name = "agri-resource", fallbackFactory = ResourceSeriesClientFallback.class)
public interface ResourceSeriesClient {

    @GetMapping("/api/v1/env-metrics")
    ApiResponse<PageResult<EnvMetricDTO>> page(@RequestParam("parcelId") Long parcelId,
                                               @RequestParam(value = "startTime", required = false) String startTime,
                                               @RequestParam(value = "endTime", required = false) String endTime,
                                               @RequestParam("page") int page,
                                               @RequestParam("size") int size,
                                               @RequestParam("sort") String sort);

    @GetMapping("/api/v1/env-metrics/latest")
    ApiResponse<java.util.List<EnvMetricDTO>> latest(@RequestParam("parcelId") Long parcelId);

    @PostMapping("/api/v1/internal/parcels/{id}/stress-binding")
    ApiResponse<Map<String, Object>> bindStress(@PathVariable("id") Long parcelId,
                                                @RequestBody Map<String, Object> body);
}
