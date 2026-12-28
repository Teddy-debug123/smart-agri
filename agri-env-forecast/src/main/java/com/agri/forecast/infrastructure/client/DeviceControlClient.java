package com.agri.forecast.infrastructure.client;

import com.agri.common.result.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Map;

/**
 * 远程调用 agri-device：读取调控能力、下发预案自动调度
 */
@FeignClient(name = "agri-device", fallbackFactory = ForecastFallbacks.DeviceControl.class)
public interface DeviceControlClient {

    @GetMapping("/devices")
    R<List<Map<String, Object>>> list(@RequestParam("farmId") Long farmId);

    @PostMapping("/devices/dispatch")
    R<Map<String, Object>> dispatch(@RequestBody Map<String, Object> body);
}
