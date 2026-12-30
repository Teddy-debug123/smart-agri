package com.agri.alert.controller;

import com.agri.alert.client.DataClient;
import com.agri.alert.client.DeviceClient;
import com.agri.alert.entity.AlertRecord;
import com.agri.alert.entity.AlertRule;
import com.agri.alert.mapper.AlertRecordMapper;
import com.agri.alert.mapper.AlertRuleMapper;
import com.agri.common.exception.BizException;
import com.agri.common.result.R;
import com.agri.common.util.UserContext;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/alerts")
public class AlertController {

    @Autowired
    private AlertRuleMapper ruleMapper;

    @Autowired
    private AlertRecordMapper recordMapper;

    @Autowired
    private DataClient dataClient;

    @Autowired
    private DeviceClient deviceClient;

    @GetMapping("/rules")
    public R<List<AlertRule>> rules(@RequestParam(value = "farmId", required = false) Long farmId) {
        return R.ok(ruleMapper.selectList(new LambdaQueryWrapper<AlertRule>()
                .eq(farmId != null, AlertRule::getFarmId, farmId)
                .orderByAsc(AlertRule::getFarmId, AlertRule::getId)));
    }

    @PostMapping("/rules")
    public R<AlertRule> addRule(@RequestBody AlertRule rule) {
        if (rule.getFarmId() == null || rule.getMetric() == null
                || rule.getMinValue() == null || rule.getMaxValue() == null) {
            throw new BizException("地块、指标、上下限不能为空");
        }
        rule.setId(null);
        if (rule.getLevel() == null) {
            rule.setLevel(2);
        }
        if (rule.getEnabled() == null) {
            rule.setEnabled(1);
        }
        ruleMapper.insert(rule);
        return R.ok(rule);
    }

    @GetMapping("/records")
    public R<List<AlertRecord>> records(@RequestParam(value = "farmId", required = false) Long farmId,
                                        @RequestParam(value = "status", required = false) Integer status,
                                        @RequestParam(value = "category", required = false) String category) {
        return R.ok(recordMapper.selectList(new LambdaQueryWrapper<AlertRecord>()
                .eq(farmId != null, AlertRecord::getFarmId, farmId)
                .eq(status != null, AlertRecord::getStatus, status)
                .eq(category != null && !category.trim().isEmpty(), AlertRecord::getCategory, category)
                .orderByDesc(AlertRecord::getCreateTime)
                .last("limit 200")));
    }

    @PostMapping("/records")
    public R<AlertRecord> createRecord(@RequestBody AlertRecord record) {
        if (record.getFarmId() == null || record.getContent() == null) {
            throw new BizException("地块与告警内容不能为空");
        }
        record.setId(null);
        if (record.getStatus() == null) {
            record.setStatus(0);
        }
        if (record.getLevel() == null) {
            record.setLevel(2);
        }
        if (record.getCategory() == null || record.getCategory().trim().isEmpty()) {
            record.setCategory(categoryOf(record.getMetric()));
        }
        record.setCreateTime(LocalDateTime.now());
        recordMapper.insert(record);
        return R.ok(record);
    }

    private String categoryOf(String metric) {
        if (metric == null) {
            return "ENV";
        }
        if (metric.startsWith("设备") || metric.contains("心跳") || metric.contains("故障")) {
            return "DEVICE";
        }
        if (metric.contains("服务") || metric.contains("系统") || metric.contains("超时")) {
            return "SYSTEM";
        }
        return "ENV";
    }

    @PostMapping("/records/{id}/handle")
    public R<AlertRecord> handle(@PathVariable("id") Long id,
                                 @RequestParam(value = "handler", required = false) String handler) {
        AlertRecord record = recordMapper.selectById(id);
        if (record == null) {
            throw new BizException("告警记录不存在");
        }
        record.setStatus(1);
        record.setHandleTime(LocalDateTime.now());
        record.setHandler(handler == null ? "系统管理员" : handler);
        recordMapper.updateById(record);
        return R.ok(record);
    }

    @PostMapping("/check")
    public R<List<AlertRecord>> check(@RequestParam("farmId") Long farmId) {
        List<AlertRule> rules = ruleMapper.selectList(new LambdaQueryWrapper<AlertRule>()
                .eq(AlertRule::getFarmId, farmId)
                .eq(AlertRule::getEnabled, 1));
        if (rules.isEmpty()) {
            return R.ok(Collections.emptyList());
        }

        List<Map<String, Object>> latest;
        try {
            R<List<Map<String, Object>>> resp = dataClient.latest(farmId);
            latest = resp == null || resp.getData() == null ? Collections.emptyList() : resp.getData();
        } catch (Exception e) {
            throw new BizException("数据服务不可用，无法巡检：" + e.getMessage());
        }

        List<AlertRecord> created = new ArrayList<>();
        for (AlertRule rule : rules) {
            Map<String, Object> item = null;
            for (Map<String, Object> l : latest) {
                if (rule.getMetric().equals(String.valueOf(l.get("metric")))) {
                    item = l;
                    break;
                }
            }
            if (item == null || item.get("value") == null) {
                continue;
            }
            BigDecimal value = new BigDecimal(String.valueOf(item.get("value")));
            boolean tooLow = rule.getMinValue() != null && value.compareTo(rule.getMinValue()) < 0;
            boolean tooHigh = rule.getMaxValue() != null && value.compareTo(rule.getMaxValue()) > 0;
            if (!tooLow && !tooHigh) {
                continue;
            }

            Integer recent = recordMapper.selectCount(new LambdaQueryWrapper<AlertRecord>()
                    .eq(AlertRecord::getRuleId, rule.getId())
                    .gt(AlertRecord::getCreateTime, LocalDateTime.now().minusMinutes(30)));
            if (recent != null && recent > 0) {
                continue;
            }

            AlertRecord record = new AlertRecord();
            record.setRuleId(rule.getId());
            record.setFarmId(farmId);
            record.setMetric(rule.getMetric());
            record.setValue(value);
            record.setLevel(rule.getLevel());
            record.setStatus(0);
            record.setContent(buildContent(rule, value, tooHigh));
            if (item.get("deviceNo") != null) {
                record.setDeviceNo(String.valueOf(item.get("deviceNo")));
            }
            recordMapper.insert(record);
            created.add(record);
        }
        return R.ok(created);
    }

    private String buildContent(AlertRule rule, BigDecimal value, boolean tooHigh) {
        String levelName = rule.getLevel() != null && rule.getLevel() == 3 ? "严重"
                : (rule.getLevel() != null && rule.getLevel() == 1 ? "提示" : "警告");
        String direction = tooHigh ? "高于上限" : "低于下限";
        String limit = tooHigh ? rule.getMaxValue().toString() : rule.getMinValue().toString();
        return String.format("%s告警：%s当前值 %s，%s %s", levelName, rule.getMetric(), value, direction, limit);
    }

    private static final long HEARTBEAT_TIMEOUT_MINUTES = 30L;

    private static final long DEVICE_DEDUPE_MINUTES = 30L;

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @PostMapping("/check-device")
    public R<List<AlertRecord>> checkDevice(@RequestParam("farmId") Long farmId) {
        List<Map<String, Object>> devices;
        try {
            R<List<Map<String, Object>>> resp = deviceClient.list(farmId);
            devices = resp == null || resp.getData() == null ? Collections.emptyList() : resp.getData();
        } catch (Exception e) {
            throw new BizException("设备服务不可用，无法巡检：" + e.getMessage());
        }
        if (devices.isEmpty()) {
            return R.ok(Collections.emptyList());
        }

        LocalDateTime now = LocalDateTime.now();
        List<AlertRecord> created = new ArrayList<>();
        for (Map<String, Object> d : devices) {
            Object noObj = d.get("deviceNo");
            if (noObj == null) {
                continue;
            }
            String deviceNo = String.valueOf(noObj);
            String name = d.get("name") == null ? deviceNo : String.valueOf(d.get("name"));
            String type = d.get("type") == null ? "" : String.valueOf(d.get("type"));
            int status = d.get("status") == null ? 0 : Integer.parseInt(String.valueOf(d.get("status")));
            LocalDateTime beat = parseTime(d.get("lastHeartbeat"));
            boolean actuator = "IRRIGATION".equals(type) || "FAN".equals(type) || "SHADE".equals(type);

            String metric;
            int level;
            String content;
            if (status != 1) {
                if (actuator) {
                    metric = "设备故障";
                    level = 3;
                    content = "执行器失联：" + name + "（" + deviceNo + "）离线，调控动作无法下发，请检查供电与网关";
                } else {
                    metric = "设备离线";
                    level = 2;
                    content = "设备离线：" + name + "（" + deviceNo + "）"
                            + (beat == null ? "无心跳记录" : "最后心跳 " + beat.format(TIME_FMT));
                }
            } else if (beat != null && beat.isBefore(now.minusMinutes(HEARTBEAT_TIMEOUT_MINUTES))) {
                metric = "心跳超时";
                level = actuator ? 2 : 1;
                content = "心跳超时：" + name + "（" + deviceNo + "）超过 "
                        + HEARTBEAT_TIMEOUT_MINUTES + " 分钟未上报，最后心跳 " + beat.format(TIME_FMT);
            } else {
                continue;
            }

            Integer recent = recordMapper.selectCount(new LambdaQueryWrapper<AlertRecord>()
                    .eq(AlertRecord::getCategory, "DEVICE")
                    .eq(AlertRecord::getDeviceNo, deviceNo)
                    .eq(AlertRecord::getMetric, metric)
                    .gt(AlertRecord::getCreateTime, now.minusMinutes(DEVICE_DEDUPE_MINUTES)));
            if (recent != null && recent > 0) {
                continue;
            }

            AlertRecord record = new AlertRecord();
            record.setFarmId(farmId);
            record.setDeviceNo(deviceNo);
            record.setMetric(metric);
            record.setCategory("DEVICE");
            record.setLevel(level);
            record.setStatus(0);
            record.setContent(content);
            record.setCreateTime(now);
            recordMapper.insert(record);
            created.add(record);
        }
        return R.ok(created);
    }

    @PostMapping("/check-all")
    public R<Map<String, Object>> checkAll(@RequestParam("farmId") Long farmId) {
        List<AlertRecord> env = new ArrayList<>();
        List<AlertRecord> device = new ArrayList<>();
        String envError = null;
        String deviceError = null;
        try {
            R<List<AlertRecord>> r = check(farmId);
            if (r != null && r.getData() != null) {
                env = r.getData();
            }
        } catch (Exception e) {
            envError = e.getMessage();
        }
        try {
            R<List<AlertRecord>> r = checkDevice(farmId);
            if (r != null && r.getData() != null) {
                device = r.getData();
            }
        } catch (Exception e) {
            deviceError = e.getMessage();
        }
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("envCount", env.size());
        map.put("deviceCount", device.size());
        map.put("total", env.size() + device.size());
        List<AlertRecord> all = new ArrayList<>(env);
        all.addAll(device);
        map.put("records", all);
        if (envError != null) {
            map.put("envError", envError);
        }
        if (deviceError != null) {
            map.put("deviceError", deviceError);
        }
        return R.ok(map);
    }

    private LocalDateTime parseTime(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            String norm = text.length() > 19 ? text.substring(0, 19) : text;
            if (norm.length() > 10 && norm.charAt(10) == 'T') {
                norm = norm.substring(0, 10) + " " + norm.substring(11);
            }
            return LocalDateTime.parse(norm, TIME_FMT);
        } catch (Exception e) {
            return null;
        }
    }
}
