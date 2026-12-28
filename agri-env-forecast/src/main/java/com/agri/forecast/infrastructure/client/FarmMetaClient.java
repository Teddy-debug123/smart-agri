package com.agri.forecast.infrastructure.client;

import com.agri.common.result.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.Map;

/**
 * 远程读取 agri-farm 地块温室围护结构参数
 */
@FeignClient(name = "agri-farm", fallbackFactory = ForecastFallbacks.FarmMeta.class)
public interface FarmMetaClient {

    @GetMapping("/farms/{id}")
    R<Map<String, Object>> get(@PathVariable("id") Long id);
}
