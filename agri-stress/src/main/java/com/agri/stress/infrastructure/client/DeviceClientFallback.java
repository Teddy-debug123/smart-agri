package com.agri.stress.infrastructure.client;

import com.agri.common.result.R;
import com.agri.stress.infrastructure.client.dto.DeviceInfo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

@Slf4j
@Component
public class DeviceClientFallback implements FallbackFactory<DeviceClient> {

    @Override
    public DeviceClient create(Throwable cause) {
        String reason = cause == null ? "unknown" : cause.getMessage();
        return new DeviceClient() {
            @Override
            public R<List<DeviceInfo>> list(Long farmId) {
                log.warn("agri-device 设备查询降级 farmId={}, cause={}", farmId, reason);
                return R.ok(Collections.emptyList());
            }
        };
    }
}
