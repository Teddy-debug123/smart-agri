package com.agri.forecast.infrastructure.client;

import com.agri.contracts.common.ApiResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.Map;

@FeignClient(name = "agri-stress", fallbackFactory = ForecastFallbacks.StressPredict.class)
public interface StressPredictClient {

    @PostMapping("/api/v1/stress/predictions")
    ApiResponse<Map<String, Object>> predict(@RequestBody Map<String, Object> body);
}
