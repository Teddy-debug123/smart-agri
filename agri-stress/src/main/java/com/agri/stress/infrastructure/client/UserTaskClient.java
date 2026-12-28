package com.agri.stress.infrastructure.client;

import com.agri.common.result.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.Map;

/**
 * 远程调用 agri-user：农事干预处方下发给农户
 */
@FeignClient(name = "agri-user", fallbackFactory = UserTaskClientFallback.class)
public interface UserTaskClient {

    @PostMapping("/users/tasks")
    R<Map<String, Object>> createTask(@RequestBody Map<String, Object> body);
}
