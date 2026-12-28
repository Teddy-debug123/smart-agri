package com.agri.alert.client;

import com.agri.common.result.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.Map;

/**
 * 远程调用设备服务，查询告警来源设备信息
 */
@FeignClient(name = "agri-device")
public interface DeviceClient {

    @GetMapping("/devices/by-no/{deviceNo}")
    R<Map<String, Object>> byNo(@PathVariable("deviceNo") String deviceNo);
}
