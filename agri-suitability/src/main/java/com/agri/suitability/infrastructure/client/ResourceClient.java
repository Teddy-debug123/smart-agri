package com.agri.suitability.infrastructure.client;

import com.agri.contracts.common.ApiResponse;
import com.agri.contracts.common.PageResult;
import com.agri.contracts.dto.ParcelBaselineDTO;
import com.agri.contracts.dto.ParcelDTO;
import com.agri.contracts.dto.SuitabilityBindingDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 远程调用 agri-resource：拉取资源基线、全量地块清单，回写评估结果绑定
 */
@FeignClient(name = "agri-resource", fallbackFactory = ResourceClientFallbackFactory.class)
public interface ResourceClient {

    @GetMapping("/api/v1/internal/parcels/{id}/baseline")
    ApiResponse<ParcelBaselineDTO> baseline(@PathVariable("id") Long parcelId);

    @GetMapping("/api/v1/parcels")
    ApiResponse<PageResult<ParcelDTO>> listParcels(@RequestParam("page") int page,
                                                   @RequestParam("size") int size);

    @PostMapping("/api/v1/internal/parcels/{id}/suitability-binding")
    ApiResponse<SuitabilityBindingDTO> bindSuitability(@PathVariable("id") Long parcelId,
                                                       @RequestBody SuitabilityBindingDTO dto);
}
