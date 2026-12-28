package com.agri.data.client;

import com.agri.common.result.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

import java.util.Map;

/**
 * 远程调用设备服务：校验设备是否存在、上报心跳
 */
@FeignClient(name = "agri-device")
public interface DeviceClient {

    @GetMapping("/devices/by-no/{deviceNo}")
    R<Map<String, Object>> byNo(@PathVariable("deviceNo") String deviceNo);

    @PostMapping("/devices/{deviceNo}/heartbeat")
    R<Void> heartbeat(@PathVariable("deviceNo") String deviceNo);
}
