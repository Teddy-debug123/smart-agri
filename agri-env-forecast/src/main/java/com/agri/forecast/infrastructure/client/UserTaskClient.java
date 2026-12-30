package com.agri.forecast.infrastructure.client;

import com.agri.common.result.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.Map;

@FeignClient(name = "agri-user", fallbackFactory = ForecastFallbacks.UserTask.class)
public interface UserTaskClient {

    @PostMapping("/users/tasks")
    R<Map<String, Object>> createTask(@RequestBody Map<String, Object> body);
}
