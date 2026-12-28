package com.agri.market.client;

import com.agri.common.result.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.Map;

/**
 * 远程调用用户服务：下单人信息
 */
@FeignClient(name = "agri-user")
public interface UserClient {

    @GetMapping("/users/{id}")
    R<Map<String, Object>> user(@PathVariable("id") Long id);
}
