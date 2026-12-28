package com.agri.stress.infrastructure.client;

import com.agri.common.result.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.Map;

/**
 * 远程调用 agri-alert：生成胁迫专项告警
 */
@FeignClient(name = "agri-alert", fallbackFactory = AlertClientFallback.class)
public interface AlertClient {

    @PostMapping("/alerts/records")
    R<Map<String, Object>> create(@RequestBody Map<String, Object> body);
}
