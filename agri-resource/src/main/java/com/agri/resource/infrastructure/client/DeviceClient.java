package com.agri.resource.infrastructure.client;

import com.agri.common.result.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

import java.util.Map;

@FeignClient(name = "agri-device", fallback = DeviceClientFallback.class)
public interface DeviceClient {

    @GetMapping("/devices/by-no/{deviceNo}")
    R<Map<String, Object>> byNo(@PathVariable("deviceNo") String deviceNo);

    @PostMapping("/devices/{deviceNo}/heartbeat")
    R<Void> heartbeat(@PathVariable("deviceNo") String deviceNo);
}
