package com.agri.stress.infrastructure.client;

import com.agri.common.result.R;
import com.agri.stress.infrastructure.client.dto.DeviceInfo;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * 远程调用 agri-device：读取通风/灌溉/遮阳执行器实时状态
 */
@FeignClient(name = "agri-device", fallbackFactory = DeviceClientFallback.class)
public interface DeviceClient {

    @GetMapping("/devices")
    R<List<DeviceInfo>> list(@RequestParam("farmId") Long farmId);
}
