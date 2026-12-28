package com.agri.resource.application;

import com.agri.contracts.dto.ParcelBaselineDTO;
import com.agri.resource.domain.model.LandParcel;
import com.agri.resource.domain.repository.EnvMetricRepository;
import com.agri.resource.domain.repository.LandParcelRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 定时任务：环境指标归档、地块资源快照日切
 */
@Slf4j
@Component
public class ResourceScheduledTasks {

    private final EnvMetricRepository envMetricRepository;
    private final LandParcelRepository parcelRepository;
    private final ResourceBaselineService baselineService;
    private final ResourceSnapshotService snapshotService;

    @Value("${agri.resource.archive.retain-days:180}")
    private int retainDays;

    public ResourceScheduledTasks(EnvMetricRepository envMetricRepository, LandParcelRepository parcelRepository,
                                  ResourceBaselineService baselineService, ResourceSnapshotService snapshotService) {
        this.envMetricRepository = envMetricRepository;
        this.parcelRepository = parcelRepository;
        this.baselineService = baselineService;
        this.snapshotService = snapshotService;
    }

    /**
     * 每日 02:30 归档超期环境指标到 t_env_metric_archive
     */
    @Scheduled(cron = "${agri.resource.archive.cron:0 30 2 * * ?}")
    public void archiveEnvMetrics() {
        try {
            int archived = envMetricRepository.archiveOlderThan(retainDays);
            log.info("环境指标归档任务完成，retainDays={}, archived={}", retainDays, archived);
        } catch (Exception e) {
            log.error("环境指标归档任务失败: {}", e.getMessage(), e);
        }
    }

    /**
     * 每日 02:00 为全部地块生成资源快照（数据快照表）
     */
    @Scheduled(cron = "${agri.resource.snapshot.cron:0 0 2 * * ?}")
    public void snapshotAllParcels() {
        List<LandParcel> parcels = parcelRepository.listAll();
        int success = 0;
        for (LandParcel parcel : parcels) {
            try {
                ParcelBaselineDTO baseline = baselineService.buildBaseline(parcel.getId());
                snapshotService.createSnapshot(baseline, "SCHEDULED", "system");
                success++;
            } catch (Exception e) {
                log.error("地块快照生成失败 parcelId={}, err={}", parcel.getId(), e.getMessage());
            }
        }
        log.info("地块资源快照日切任务完成，total={}, success={}", parcels.size(), success);
    }
}
