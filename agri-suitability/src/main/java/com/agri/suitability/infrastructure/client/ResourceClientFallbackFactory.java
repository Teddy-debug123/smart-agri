package com.agri.suitability.infrastructure.client;

import com.agri.contracts.common.ApiResponse;
import com.agri.contracts.common.ErrorCode;
import com.agri.contracts.common.PageResult;
import com.agri.contracts.dto.ParcelBaselineDTO;
import com.agri.contracts.dto.ParcelDTO;
import com.agri.contracts.dto.SuitabilityBindingDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

/**
 * agri-resource 熔断降级工厂：统一返回 50300 降级错误码
 */
@Slf4j
@Component
public class ResourceClientFallbackFactory implements FallbackFactory<ResourceClient> {

    @Override
    public ResourceClient create(Throwable cause) {
        String reason = cause == null ? "unknown" : cause.getMessage();
        return new ResourceClient() {
            @Override
            public ApiResponse<ParcelBaselineDTO> baseline(Long parcelId) {
                log.warn("agri-resource 基线拉取降级 parcelId={}, cause={}", parcelId, reason);
                return ApiResponse.fail(ErrorCode.DEPENDENCY_DEGRADED, "资源服务暂不可用，已降级：" + reason);
            }

            @Override
            public ApiResponse<PageResult<ParcelDTO>> listParcels(int page, int size) {
                log.warn("agri-resource 地块列表拉取降级 page={}, size={}, cause={}", page, size, reason);
                return ApiResponse.fail(ErrorCode.DEPENDENCY_DEGRADED, "资源服务暂不可用，已降级：" + reason);
            }

            @Override
            public ApiResponse<SuitabilityBindingDTO> bindSuitability(Long parcelId, SuitabilityBindingDTO dto) {
                log.warn("agri-resource 评估结果回写降级 parcelId={}, cause={}", parcelId, reason);
                return ApiResponse.fail(ErrorCode.DEPENDENCY_DEGRADED, "资源服务暂不可用，回写已降级，将由事件补偿：" + reason);
            }
        };
    }
}
