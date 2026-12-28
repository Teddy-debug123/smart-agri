package com.agri.stress.infrastructure.client;

import com.agri.contracts.common.ApiResponse;
import com.agri.contracts.common.ErrorCode;
import com.agri.contracts.common.PageResult;
import com.agri.contracts.dto.EnvMetricDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * agri-resource 降级：时序不可用时返回降级错误码，由诊断流程切换传统阈值模式
 */
@Slf4j
@Component
public class ResourceSeriesClientFallback implements FallbackFactory<ResourceSeriesClient> {

    @Override
    public ResourceSeriesClient create(Throwable cause) {
        String reason = cause == null ? "unknown" : cause.getMessage();
        return new ResourceSeriesClient() {
            @Override
            public ApiResponse<PageResult<EnvMetricDTO>> page(Long parcelId, String startTime, String endTime,
                                                              int page, int size, String sort) {
                log.warn("agri-resource 时序拉取降级 parcelId={}, cause={}", parcelId, reason);
                return ApiResponse.fail(ErrorCode.DEPENDENCY_DEGRADED, "时序服务暂不可用，已回退阈值告警：" + reason);
            }

            @Override
            public ApiResponse<List<EnvMetricDTO>> latest(Long parcelId) {
                log.warn("agri-resource 最新值拉取降级 parcelId={}, cause={}", parcelId, reason);
                return ApiResponse.fail(ErrorCode.DEPENDENCY_DEGRADED, "时序服务暂不可用：" + reason);
            }

            @Override
            public ApiResponse<Map<String, Object>> bindStress(Long parcelId, Map<String, Object> body) {
                log.warn("agri-resource 胁迫快照回写降级 parcelId={}, cause={}", parcelId, reason);
                return ApiResponse.fail(ErrorCode.DEPENDENCY_DEGRADED, "快照回写降级：" + reason);
            }
        };
    }
}
