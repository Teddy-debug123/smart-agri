package com.agri.market.client;

import com.agri.common.result.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.Map;

@FeignClient(name = "agri-farm")
public interface FarmClient {

    @GetMapping("/farms/{id}")
    R<Map<String, Object>> farm(@PathVariable("id") Long id);

    @GetMapping("/batches/{id}")
    R<Map<String, Object>> batch(@PathVariable("id") Long id);
}
