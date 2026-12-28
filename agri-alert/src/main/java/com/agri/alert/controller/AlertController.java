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
import java.util.ArrayList;
import java.util.Collections;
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
                                        @RequestParam(value = "status", required = false) Integer status) {
        return R.ok(recordMapper.selectList(new LambdaQueryWrapper<AlertRecord>()
                .eq(farmId != null, AlertRecord::getFarmId, farmId)
                .eq(status != null, AlertRecord::getStatus, status)
                .orderByDesc(AlertRecord::getCreateTime)
                .last("limit 100")));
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
        record.setCreateTime(LocalDateTime.now());
        recordMapper.insert(record);
        return R.ok(record);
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

    /**
     * 规则巡检：拉取地块最新数据，逐条阈值规则比对，越界即生成告警（30 分钟内同规则不重复告警）
     */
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
}
