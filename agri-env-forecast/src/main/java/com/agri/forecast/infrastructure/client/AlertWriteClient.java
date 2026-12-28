package com.agri.forecast.infrastructure.client;

import com.agri.common.result.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.Map;

/**
 * 远程调用 agri-alert：风险预告推送
 */
@FeignClient(name = "agri-alert", fallbackFactory = ForecastFallbacks.AlertWrite.class)
public interface AlertWriteClient {

    @PostMapping("/alerts/records")
    R<Map<String, Object>> create(@RequestBody Map<String, Object> body);
}
