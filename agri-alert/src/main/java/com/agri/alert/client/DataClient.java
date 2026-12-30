package com.agri.alert.client;

import com.agri.common.result.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Map;

@FeignClient(name = "agri-resource")
public interface DataClient {

    @GetMapping("/data/latest")
    R<List<Map<String, Object>>> latest(@RequestParam("farmId") Long farmId);
}
