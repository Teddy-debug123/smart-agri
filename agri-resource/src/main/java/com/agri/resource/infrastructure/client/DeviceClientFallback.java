package com.agri.resource.infrastructure.client;

import com.agri.common.result.R;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 设备服务熔断降级：返回 50300 标记，由上报业务决定放行（不丢数据）
 */
@Slf4j
@Component
public class DeviceClientFallback implements DeviceClient {

    @Override
    public R<Map<String, Object>> byNo(String deviceNo) {
        log.warn("设备服务降级：跳过设备注册校验 deviceNo={}", deviceNo);
        return new R<>(50300, "设备服务已降级", null);
    }

    @Override
    public R<Void> heartbeat(String deviceNo) {
        log.warn("设备服务降级：跳过心跳刷新 deviceNo={}", deviceNo);
        return new R<>(50300, "设备服务已降级", null);
    }
}
