package com.agri.stress.application;

import com.agri.stress.infrastructure.config.StressToleranceProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 实时巡检任务：按固定频率对配置地块做一次「最新采集时刻」实时诊断，
 * 与 MQ 流式诊断形成互补（时序库有历史数据即可持续产出结论）
 */
@Slf4j
@Component
public class StressScanJob {

    private final StressToleranceProperties properties;
    private final StressCommandService commandService;

    public StressScanJob(StressToleranceProperties properties, StressCommandService commandService) {
        this.properties = properties;
        this.commandService = commandService;
    }

    @Scheduled(cron = "${agri.stress.auto-scan-cron:0 */5 * * * ?}")
    public void scan() {
        if (!properties.isAutoScanEnabled()) {
            return;
        }
        String ids = properties.getScanParcelIds();
        if (ids == null || ids.trim().isEmpty()) {
            return;
        }
        for (String part : ids.split(",")) {
            try {
                Long parcelId = Long.valueOf(part.trim());
                commandService.diagnoseAsync(parcelId, "REALTIME");
            } catch (NumberFormatException e) {
                log.warn("巡检地块ID非法：{}", part);
            }
        }
    }
}
