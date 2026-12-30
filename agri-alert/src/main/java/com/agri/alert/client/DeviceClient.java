package com.agri.alert.client;

import com.agri.common.result.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Map;

@FeignClient(name = "agri-device")
public interface DeviceClient {

    @GetMapping("/devices/by-no/{deviceNo}")
    R<Map<String, Object>> byNo(@PathVariable("deviceNo") String deviceNo);

    @GetMapping("/devices")
    R<List<Map<String, Object>>> list(@RequestParam(value = "farmId", required = false) Long farmId);
}
