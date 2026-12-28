package com.agri.stress.application;

import com.agri.stress.domain.model.RootCause;
import com.agri.stress.domain.model.StressDiagnosis;
import com.agri.stress.domain.model.StressEventRecord;
import com.agri.stress.domain.model.StressLevel;
import com.agri.stress.domain.model.StressPrescription;
import com.agri.stress.domain.model.StressType;
import com.agri.stress.interfaces.dto.DiagnosisVO;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 领域对象 → 视图对象 装配器
 */
public final class StressAssembler {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private StressAssembler() {
    }

    public static DiagnosisVO toVO(StressDiagnosis d, List<StressEventRecord> events,
                                   List<StressPrescription> prescriptions) {
        DiagnosisVO vo = new DiagnosisVO();
        vo.setId(d.getId());
        vo.setDiagnosisNo(d.getDiagnosisNo());
        vo.setParcelId(d.getParcelId());
        vo.setCropName(d.getCropName());
        vo.setGrowthStage(d.getGrowthStage());
        vo.setMode(d.getMode());
        vo.setWindowStart(d.getWindowStart());
        vo.setWindowEnd(d.getWindowEnd());
        vo.setStressLevel(d.getStressLevel());
        vo.setStressLevelLabel(StressLevel.of(d.getStressLevel()).getLabel());
        vo.setDominantType(d.getDominantType());
        StressType dt = StressType.of(d.getDominantType());
        vo.setDominantTypeLabel(dt == null ? null : dt.getLabel());
        vo.setAccumulatedMinutes(d.getAccumulatedMinutes());
        vo.setAccumulateIndex(d.getAccumulateIndex());
        vo.setInstantExceeded(d.getInstantExceeded() != null && d.getInstantExceeded() == 1);
        vo.setRootCause(d.getRootCause());
        vo.setRootCauseLabel(RootCause.of(d.getRootCause()).getLabel());
        vo.setDataQuality(d.getDataQuality());
        vo.setSummary(d.getSummary());
        vo.setCreatedAt(d.getCreatedAt());
        vo.setEvents(events == null ? new ArrayList<>() : events.stream().map(StressAssembler::toEvent).collect(Collectors.toList()));
        vo.setPrescriptions(prescriptions == null ? new ArrayList<>()
                : prescriptions.stream().map(StressAssembler::toPrescription).collect(Collectors.toList()));
        return vo;
    }

    public static DiagnosisVO.EventVO toEvent(StressEventRecord e) {
        DiagnosisVO.EventVO vo = new DiagnosisVO.EventVO();
        vo.setStressType(e.getStressType());
        StressType t = StressType.of(e.getStressType());
        vo.setStressTypeLabel(t == null ? e.getStressType() : t.getLabel());
        vo.setStressLevel(e.getStressLevel());
        vo.setAccumulatedMinutes(e.getAccumulatedMinutes());
        vo.setPeakValue(e.getPeakValue());
        vo.setThresholdValue(e.getThresholdValue());
        vo.setExceedRatio(e.getExceedRatio());
        vo.setRootCause(e.getRootCause());
        vo.setStartedAt(e.getStartedAt());
        vo.setEndedAt(e.getEndedAt());
        return vo;
    }

    public static DiagnosisVO.PrescriptionVO toPrescription(StressPrescription p) {
        DiagnosisVO.PrescriptionVO vo = new DiagnosisVO.PrescriptionVO();
        vo.setId(p.getId());
        vo.setStressType(p.getStressType());
        StressType t = StressType.of(p.getStressType());
        vo.setStressTypeLabel(t == null ? p.getStressType() : t.getLabel());
        vo.setStressLevel(p.getStressLevel());
        vo.setTitle(p.getTitle());
        vo.setActions(parseActions(p.getActionsJson()));
        vo.setUrgency(p.getUrgency());
        vo.setStatus(p.getStatus());
        vo.setDispatchedAt(p.getDispatchedAt());
        return vo;
    }

    private static List<String> parseActions(String json) {
        if (json == null || json.isEmpty()) {
            return new ArrayList<>();
        }
        try {
            return MAPPER.readValue(json, new TypeReference<List<String>>() {
            });
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }
}
