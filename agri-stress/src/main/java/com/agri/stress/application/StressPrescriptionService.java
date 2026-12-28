package com.agri.stress.application;

import com.agri.common.result.R;
import com.agri.contracts.event.EventTypes;
import com.agri.stress.domain.model.StressDiagnosis;
import com.agri.stress.domain.model.StressLevel;
import com.agri.stress.domain.model.StressPrescription;
import com.agri.stress.domain.model.StressType;
import com.agri.stress.domain.service.StressEventResult;
import com.agri.stress.infrastructure.client.UserTaskClient;
import com.agri.stress.infrastructure.mq.StressEventPublisher;
import com.agri.stress.infrastructure.persistence.mapper.StressPrescriptionMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 分级农事处置处方：按胁迫类型与等级生成动作，并下发 agri-user 形成农户任务
 */
@Slf4j
@Service
public class StressPrescriptionService {

    private final StressPrescriptionMapper prescriptionMapper;
    private final UserTaskClient userTaskClient;
    private final StressEventPublisher eventPublisher;
    private final ObjectMapper objectMapper;

    public StressPrescriptionService(StressPrescriptionMapper prescriptionMapper, UserTaskClient userTaskClient,
                                     StressEventPublisher eventPublisher, ObjectMapper objectMapper) {
        this.prescriptionMapper = prescriptionMapper;
        this.userTaskClient = userTaskClient;
        this.eventPublisher = eventPublisher;
        this.objectMapper = objectMapper;
    }

    /**
     * 依据诊断结论生成处方（仅在有胁迫时生成）
     */
    public List<StressPrescription> build(StressDiagnosis diagnosis, List<StressEventResult> events) {
        List<StressPrescription> created = new ArrayList<>();
        for (StressEventResult event : events) {
            StressType type = StressType.of(event.getStressType());
            if (type == null) {
                continue;
            }
            StressPrescription p = new StressPrescription();
            p.setDiagnosisId(diagnosis.getId());
            p.setParcelId(diagnosis.getParcelId());
            p.setStressType(event.getStressType());
            p.setStressLevel(event.getStressLevel());
            p.setTitle(String.format("%s%s处置 · 地块%s", type.getLabel(),
                    StressLevel.of(event.getStressLevel()).getLabel(), diagnosis.getParcelId()));
            p.setActionsJson(writeActions(type));
            p.setUrgency(urgencyOf(event.getStressLevel()));
            p.setStatus("PENDING");
            p.setCreateTime(LocalDateTime.now());
            prescriptionMapper.insert(p);
            created.add(p);
        }
        return created;
    }

    public List<StressPrescription> listByParcel(Long parcelId) {
        return prescriptionMapper.selectList(new LambdaQueryWrapper<StressPrescription>()
                .eq(StressPrescription::getParcelId, parcelId)
                .orderByDesc(StressPrescription::getId)
                .last("limit 30"));
    }

    public List<StressPrescription> listByDiagnosis(Long diagnosisId) {
        return prescriptionMapper.selectList(new LambdaQueryWrapper<StressPrescription>()
                .eq(StressPrescription::getDiagnosisId, diagnosisId)
                .orderByDesc(StressPrescription::getId));
    }

    /**
     * 处方下发：写入 agri-user 农事任务，失败时保留待下发状态可重试
     */
    public Map<String, Object> dispatch(Long prescriptionId, Long userId) {
        StressPrescription p = prescriptionMapper.selectById(prescriptionId);
        if (p == null) {
            throw new com.agri.contracts.exception.ApiException(com.agri.contracts.common.ErrorCode.NOT_FOUND,
                    "处方不存在：" + prescriptionId);
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("userId", userId);
        body.put("farmId", p.getParcelId());
        body.put("sourceService", "agri-stress");
        body.put("sourceNo", "RX" + p.getId());
        body.put("title", p.getTitle());
        body.put("content", p.getActionsJson());
        body.put("urgency", p.getUrgency());
        Map<String, Object> result = new LinkedHashMap<>();
        try {
            R<Map<String, Object>> resp = userTaskClient.createTask(body);
            boolean ok = resp != null && resp.getCode() != null && resp.getCode() == 200;
            p.setStatus(ok ? "DISPATCHED" : "PENDING");
            p.setAssignedTo(userId);
            p.setDispatchNote(ok ? "已下发农户任务" : resp == null ? "下发失败" : resp.getMsg());
            if (ok) {
                p.setDispatchedAt(LocalDateTime.now());
            }
            prescriptionMapper.updateById(p);
            result.put("success", ok);
            result.put("message", p.getDispatchNote());
            if (ok) {
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("prescriptionId", p.getId());
                payload.put("parcelId", p.getParcelId());
                payload.put("stressType", p.getStressType());
                payload.put("stressLevel", p.getStressLevel());
                payload.put("assignedTo", userId);
                eventPublisher.publish(EventTypes.STRESS_PRESCRIPTION_DISPATCHED, payload);
            }
        } catch (Exception e) {
            p.setStatus("PENDING");
            p.setDispatchNote("下发异常：" + e.getMessage());
            prescriptionMapper.updateById(p);
            result.put("success", false);
            result.put("message", p.getDispatchNote());
        }
        result.put("prescriptionId", prescriptionId);
        result.put("status", p.getStatus());
        return result;
    }

    private String urgencyOf(String level) {
        StressLevel l = StressLevel.of(level);
        if (l == StressLevel.HIGH) {
            return "IMMEDIATE";
        }
        if (l == StressLevel.MEDIUM) {
            return "TODAY";
        }
        return "NORMAL";
    }

    private String writeActions(StressType type) {
        List<String> actions;
        switch (type) {
            case HEAT:
                actions = Arrays.asList("开启顶部通风口与环流风机，优先置换棚内热空气",
                        "遮阳网展开 30%~50%，削弱正午辐射热",
                        "少量多次滴灌补水，避免根区高温与干旱叠加");
                break;
            case DROUGHT:
                actions = Arrays.asList("按 8~12 m³/亩 滴灌补水，分两次完成",
                        "检查灌溉执行器、管网压力与滴头堵塞",
                        "行间覆盖秸秆或地膜，降低无效蒸发");
                break;
            case HIGH_LIGHT:
                actions = Arrays.asList("展开外遮阳或启动微雾降温",
                        "检查遮阳电机行程与限位，避免卡滞",
                        "强光时段避免整枝打杈，减少伤口失水");
                break;
            case LOW_LIGHT:
                actions = Arrays.asList("开启补光灯（红蓝配比约 4:1），每日补光 2~3 小时",
                        "清洁棚膜与屋面尘污，恢复透光率",
                        "适当疏叶，改善冠层受光");
                break;
            case HUMID_STUFFY:
                actions = Arrays.asList("开启顶部通风与环流风机，强制换气降湿",
                        "控制灌溉频次，避免傍晚大水漫灌",
                        "必要时联动除湿或短时加温除湿");
                break;
            default:
                actions = new ArrayList<>();
        }
        try {
            return objectMapper.writeValueAsString(actions);
        } catch (Exception e) {
            return "[]";
        }
    }
}
