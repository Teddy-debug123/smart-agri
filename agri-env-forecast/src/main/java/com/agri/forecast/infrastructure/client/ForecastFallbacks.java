package com.agri.forecast.infrastructure.client;

import com.agri.common.result.R;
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

public final class ForecastFallbacks {

    private ForecastFallbacks() {
    }

    @Slf4j
    @Component
    public static class ResourceHistory implements FallbackFactory<ResourceHistoryClient> {
        @Override
        public ResourceHistoryClient create(Throwable cause) {
            String reason = cause == null ? "unknown" : cause.getMessage();
            return new ResourceHistoryClient() {
                @Override
                public ApiResponse<PageResult<EnvMetricDTO>> page(Long parcelId, String startTime, String endTime,
                                                                  int page, int size, String sort) {
                    log.warn("agri-resource 历史时序降级 parcelId={}, cause={}", parcelId, reason);
                    return ApiResponse.fail(ErrorCode.DEPENDENCY_DEGRADED, "历史时序不可用：" + reason);
                }

                @Override
                public ApiResponse<List<EnvMetricDTO>> latest(Long parcelId) {
                    return ApiResponse.fail(ErrorCode.DEPENDENCY_DEGRADED, "最新时序不可用：" + reason);
                }
            };
        }
    }

    @Slf4j
    @Component
    public static class FarmMeta implements FallbackFactory<FarmMetaClient> {
        @Override
        public FarmMetaClient create(Throwable cause) {
            String reason = cause == null ? "unknown" : cause.getMessage();
            return id -> {
                log.warn("agri-farm 地块参数降级 id={}, cause={}", id, reason);
                return R.ok(Collections.emptyMap());
            };
        }
    }

    @Slf4j
    @Component
    public static class DeviceControl implements FallbackFactory<DeviceControlClient> {
        @Override
        public DeviceControlClient create(Throwable cause) {
            String reason = cause == null ? "unknown" : cause.getMessage();
            return new DeviceControlClient() {
                @Override
                public R<List<Map<String, Object>>> list(Long farmId) {
                    return R.ok(Collections.emptyList());
                }

                @Override
                public R<Map<String, Object>> dispatch(Map<String, Object> body) {
                    log.warn("agri-device 预案下发降级, cause={}", reason);
                    return R.fail("设备服务暂不可用：" + reason);
                }
            };
        }
    }

    @Slf4j
    @Component
    public static class StressPredict implements FallbackFactory<StressPredictClient> {
        @Override
        public StressPredictClient create(Throwable cause) {
            String reason = cause == null ? "unknown" : cause.getMessage();
            return body -> {
                log.warn("agri-stress 预胁迫推演降级, cause={}", reason);
                return ApiResponse.fail(ErrorCode.DEPENDENCY_DEGRADED, "胁迫服务暂不可用，预胁迫窗口缺失：" + reason);
            };
        }
    }

    @Slf4j
    @Component
    public static class UserTask implements FallbackFactory<UserTaskClient> {
        @Override
        public UserTaskClient create(Throwable cause) {
            String reason = cause == null ? "unknown" : cause.getMessage();
            return body -> {
                log.warn("agri-user 农事任务生成降级, cause={}", reason);
                return R.fail("用户服务暂不可用，任务未生成：" + reason);
            };
        }
    }

    @Slf4j
    @Component
    public static class AlertWrite implements FallbackFactory<AlertWriteClient> {
        @Override
        public AlertWriteClient create(Throwable cause) {
            String reason = cause == null ? "unknown" : cause.getMessage();
            return body -> {
                log.warn("agri-alert 风险预告降级, cause={}", reason);
                return R.fail("告警服务暂不可用：" + reason);
            };
        }
    }
}
