package com.agri.resource.application;

import cn.hutool.crypto.digest.DigestUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.agri.contracts.dto.ParcelBaselineDTO;
import com.agri.resource.domain.model.ResourceSnapshot;
import com.agri.resource.domain.repository.ResourceSnapshotRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class ResourceSnapshotService {

    private final ResourceSnapshotRepository snapshotRepository;
    private final ObjectMapper objectMapper;

    public ResourceSnapshotService(ResourceSnapshotRepository snapshotRepository, ObjectMapper objectMapper) {
        this.snapshotRepository = snapshotRepository;
        this.objectMapper = objectMapper;
    }

    public ResourceSnapshot createSnapshot(ParcelBaselineDTO baseline, String source, String operator) {
        if (baseline == null || baseline.getParcel() == null) {
            throw new IllegalArgumentException("基线数据为空，无法生成快照");
        }

        baseline.setDataVersion(null);
        baseline.setSnapshotId(null);
        baseline.setSnapshotNo(null);
        String payload;
        try {
            payload = objectMapper.writeValueAsString(baseline);
        } catch (Exception e) {
            throw new IllegalStateException("快照序列化失败: " + e.getMessage(), e);
        }
        String dataVersion = DigestUtil.sha256Hex(payload);
        String snapshotNo = "SN" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + IdUtil.fastSimpleUUID().substring(0, 6).toUpperCase();

        ResourceSnapshot snapshot = new ResourceSnapshot();
        snapshot.setSnapshotNo(snapshotNo);
        snapshot.setParcelId(baseline.getParcel().getId());
        snapshot.setVersion(baseline.getParcel().getVersion());
        snapshot.setPayload(payload);
        snapshot.setDataVersion(dataVersion);
        snapshot.setChecksum(dataVersion);
        snapshot.setSource(source);
        snapshot.setTraceId(MDC.get("traceId"));
        snapshot.setCreatedBy(StrUtil.blankToDefault(operator, "system"));
        snapshot.setCreateTime(LocalDateTime.now());
        snapshotRepository.insert(snapshot);

        baseline.setDataVersion(dataVersion);
        baseline.setSnapshotId(snapshot.getId());
        baseline.setSnapshotNo(snapshotNo);
        baseline.setCapturedAt(LocalDateTime.now());
        return snapshot;
    }

    public List<ResourceSnapshot> listByParcel(Long parcelId, int limit) {
        return snapshotRepository.listByParcel(parcelId, limit);
    }
}
