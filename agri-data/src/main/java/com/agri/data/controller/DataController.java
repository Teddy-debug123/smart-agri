package com.agri.data.controller;

import com.agri.common.exception.BizException;
import com.agri.common.result.R;
import com.agri.data.client.DeviceClient;
import com.agri.data.entity.SensorData;
import com.agri.data.mapper.SensorDataMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/data")
public class DataController {

    @Autowired
    private SensorDataMapper sensorDataMapper;

    @Autowired
    private DeviceClient deviceClient;

    /**
     * 设备上报数据：先远程校验设备，再落库，并刷新设备心跳
     */
    @PostMapping("/report")
    public R<SensorData> report(@RequestBody SensorData data) {
        if (data.getDeviceNo() == null || data.getMetric() == null || data.getValue() == null) {
            throw new BizException("设备编号、指标、值不能为空");
        }
        try {
            com.agri.common.result.R<Map<String, Object>> device = deviceClient.byNo(data.getDeviceNo());
            if (device == null || device.getCode() == null || device.getCode() != 200) {
                throw new BizException("设备未注册：" + data.getDeviceNo());
            }
            if (data.getFarmId() == null) {
                Object farmId = device.getData().get("farmId");
                data.setFarmId(farmId == null ? null : Long.valueOf(farmId.toString()));
            }
            deviceClient.heartbeat(data.getDeviceNo());
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            // 设备服务不可用时，仍允许数据入库，避免数据丢失
        }
        data.setId(null);
        if (data.getCollectTime() == null) {
            data.setCollectTime(LocalDateTime.now());
        }
        sensorDataMapper.insert(data);
        return R.ok(data);
    }

    @GetMapping
    public R<List<SensorData>> list(@RequestParam("farmId") Long farmId,
                                    @RequestParam(value = "metric", required = false) String metric,
                                    @RequestParam(value = "limit", defaultValue = "50") Integer limit) {
        return R.ok(sensorDataMapper.selectList(new LambdaQueryWrapper<SensorData>()
                .eq(SensorData::getFarmId, farmId)
                .eq(metric != null && !metric.isEmpty(), SensorData::getMetric, metric)
                .orderByDesc(SensorData::getCollectTime)
                .last("limit " + Math.min(limit, 500))));
    }

    @GetMapping("/latest")
    public R<List<SensorData>> latest(@RequestParam("farmId") Long farmId) {
        return R.ok(sensorDataMapper.selectLatestByFarm(farmId));
    }

    @GetMapping("/stats/daily")
    public R<List<Map<String, Object>>> daily(@RequestParam("farmId") Long farmId,
                                              @RequestParam("metric") String metric,
                                              @RequestParam(value = "days", defaultValue = "7") Integer days) {
        return R.ok(sensorDataMapper.selectDailyAvg(farmId, metric, days));
    }

    @GetMapping("/stats/summary")
    public R<List<Map<String, Object>>> summary(@RequestParam("farmId") Long farmId) {
        return R.ok(sensorDataMapper.selectSummary(farmId));
    }
}
