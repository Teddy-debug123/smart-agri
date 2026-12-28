package com.agri.stress.infrastructure.client;

import com.agri.common.result.R;
import com.agri.stress.infrastructure.client.dto.BatchInfo;
import com.agri.stress.infrastructure.client.dto.FarmInfo;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

/**
 * 远程调用 agri-farm：读取地块、作物品种、当前生育期
 */
@FeignClient(name = "agri-farm", fallbackFactory = FarmClientFallback.class)
public interface FarmClient {

    @GetMapping("/farms/{id}")
    R<FarmInfo> get(@PathVariable("id") Long id);

    @GetMapping("/farms/{farmId}/batches")
    R<List<BatchInfo>> batches(@PathVariable("farmId") Long farmId);
}
