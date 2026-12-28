package com.agri.device.controller;

import com.agri.common.exception.BizException;
import com.agri.common.result.R;
import com.agri.device.entity.Device;
import com.agri.device.mapper.DeviceMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/devices")
public class DeviceController {

    @Autowired
    private DeviceMapper deviceMapper;

    @GetMapping
    public R<List<Device>> list(@RequestParam(value = "farmId", required = false) Long farmId,
                                @RequestParam(value = "type", required = false) String type) {
        List<Device> list = deviceMapper.selectList(new LambdaQueryWrapper<Device>()
                .eq(farmId != null, Device::getFarmId, farmId)
                .eq(type != null && !type.isEmpty(), Device::getType, type)
                .orderByAsc(Device::getFarmId, Device::getId));
        return R.ok(list);
    }

    @GetMapping("/{id}")
    public R<Device> get(@PathVariable("id") Long id) {
        Device device = deviceMapper.selectById(id);
        if (device == null) {
            throw new BizException("设备不存在");
        }
        return R.ok(device);
    }

    @GetMapping("/by-no/{deviceNo}")
    public R<Device> byNo(@PathVariable("deviceNo") String deviceNo) {
        Device device = deviceMapper.selectOne(new LambdaQueryWrapper<Device>()
                .eq(Device::getDeviceNo, deviceNo).last("limit 1"));
        if (device == null) {
            throw new BizException("设备不存在：" + deviceNo);
        }
        return R.ok(device);
    }

    @PostMapping
    public R<Device> save(@RequestBody Device device) {
        if (device.getDeviceNo() == null || device.getFarmId() == null) {
            throw new BizException("设备编号与所属地块不能为空");
        }
        Integer exist = deviceMapper.selectCount(new LambdaQueryWrapper<Device>()
                .eq(Device::getDeviceNo, device.getDeviceNo()));
        if (exist != null && exist > 0) {
            throw new BizException("设备编号已存在");
        }
        device.setId(null);
        device.setStatus(0);
        deviceMapper.insert(device);
        return R.ok(device);
    }

    @PostMapping("/{deviceNo}/heartbeat")
    public R<Void> heartbeat(@PathVariable("deviceNo") String deviceNo) {
        Device device = deviceMapper.selectOne(new LambdaQueryWrapper<Device>()
                .eq(Device::getDeviceNo, deviceNo).last("limit 1"));
        if (device == null) {
            throw new BizException("设备不存在：" + deviceNo);
        }
        device.setStatus(1);
        device.setLastHeartbeat(LocalDateTime.now());
        deviceMapper.updateById(device);
        return R.ok();
    }

    @PutMapping("/{id}/status")
    public R<Void> updateStatus(@PathVariable("id") Long id, @RequestParam("status") Integer status) {
        Device device = deviceMapper.selectById(id);
        if (device == null) {
            throw new BizException("设备不存在");
        }
        device.setStatus(status);
        deviceMapper.updateById(device);
        return R.ok();
    }

    @GetMapping("/stats/overview")
    public R<Map<String, Object>> overview(@RequestParam(value = "farmId", required = false) Long farmId) {
        List<Device> list = deviceMapper.selectList(new LambdaQueryWrapper<Device>()
                .eq(farmId != null, Device::getFarmId, farmId));
        long online = list.stream().filter(d -> d.getStatus() != null && d.getStatus() == 1).count();
        Map<String, Object> map = new HashMap<>();
        map.put("total", list.size());
        map.put("online", online);
        map.put("offline", list.size() - online);
        return R.ok(map);
    }

    /**
     * 调控预案下发：按设备类型批量执行开关动作（供 agri-env-forecast 自动调度）
     */
    @PostMapping("/dispatch")
    @SuppressWarnings("unchecked")
    public R<Map<String, Object>> dispatch(@RequestBody Map<String, Object> body) {
        Long farmId = body.get("farmId") == null ? null : Long.valueOf(String.valueOf(body.get("farmId")));
        Object rawActions = body.get("actions");
        if (farmId == null || !(rawActions instanceof List)) {
            throw new BizException("下发参数缺少地块或动作列表");
        }
        List<Device> devices = deviceMapper.selectList(new LambdaQueryWrapper<Device>()
                .eq(Device::getFarmId, farmId));
        List<Map<String, Object>> executed = new java.util.ArrayList<>();
        for (Object item : (List<Object>) rawActions) {
            if (!(item instanceof Map)) {
                continue;
            }
            Map<String, Object> action = (Map<String, Object>) item;
            String deviceType = String.valueOf(action.get("deviceType"));
            boolean on = !"OFF".equalsIgnoreCase(String.valueOf(action.get("action")));
            String keyword = matchKeyword(deviceType);
            for (Device device : devices) {
                if (device.getType() != null && device.getType().toUpperCase().contains(keyword)) {
                    device.setStatus(on ? 1 : 0);
                    device.setLastHeartbeat(LocalDateTime.now());
                    deviceMapper.updateById(device);
                    Map<String, Object> row = new HashMap<>();
                    row.put("deviceNo", device.getDeviceNo());
                    row.put("type", device.getType());
                    row.put("status", device.getStatus());
                    row.put("window", action.get("window"));
                    executed.add(row);
                }
            }
        }
        Map<String, Object> result = new HashMap<>();
        result.put("farmId", farmId);
        result.put("affected", executed.size());
        result.put("devices", executed);
        result.put("note", body.get("note"));
        return R.ok(result);
    }

    private String matchKeyword(String deviceType) {
        if (deviceType == null) {
            return "";
        }
        String type = deviceType.toUpperCase();
        if (type.contains("FAN") || type.contains("VENT")) {
            return "FAN";
        }
        if (type.contains("IRRIG")) {
            return "IRRIG";
        }
        if (type.contains("SHADE") || type.contains("CURTAIN")) {
            return "SHADE";
        }
        if (type.contains("LIGHT")) {
            return "LIGHT";
        }
        return type;
    }
}
