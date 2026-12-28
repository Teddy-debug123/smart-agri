package com.agri.forecast.application;

import com.agri.forecast.domain.model.ForecastTask;
import com.agri.forecast.infrastructure.config.ForecastProperties;
import com.agri.forecast.infrastructure.persistence.mapper.ForecastTaskMapper;
import com.agri.forecast.interfaces.dto.CreateTaskRequest;
import com.agri.forecast.interfaces.dto.TaskVO;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 定时预推演：按配置频率为温室地块生成 24h 推演与调控预案
 */
@Slf4j
@Component
public class ForecastScheduledJob {

    private final ForecastProperties properties;
    private final ForecastTaskMapper taskMapper;
    private final ForecastCommandService commandService;
    private final ForecastTaskLauncher launcher;

    public ForecastScheduledJob(ForecastProperties properties, ForecastTaskMapper taskMapper,
                                ForecastCommandService commandService, ForecastTaskLauncher launcher) {
        this.properties = properties;
        this.taskMapper = taskMapper;
        this.commandService = commandService;
        this.launcher = launcher;
    }

    @Scheduled(cron = "${agri.forecast.auto-run-cron:0 0/30 * * * ?}")
    public void autoRun() {
        if (!properties.isAutoRunEnabled()) {
            return;
        }
        String parcels = properties.getAutoRunParcels();
        if (parcels == null || parcels.trim().isEmpty()) {
            return;
        }
        for (String part : parcels.split(",")) {
            try {
                Long parcelId = Long.valueOf(part.trim());
                Integer recent = taskMapper.selectCount(new LambdaQueryWrapper<ForecastTask>()
                        .eq(ForecastTask::getParcelId, parcelId)
                        .eq(ForecastTask::getStatus, "DONE")
                        .gt(ForecastTask::getFinishedAt, LocalDateTime.now().minusMinutes(25)));
                if (recent != null && recent > 0) {
                    continue;
                }
                CreateTaskRequest req = new CreateTaskRequest();
                req.setParcelId(parcelId);
                req.setHorizonHours(properties.getAutoRunHorizon());
                req.setScenario("NORMAL");
                TaskVO vo = commandService.create(req);
                launcher.launch(vo.getId());
                log.info("定时预推演已排队 parcelId={}, taskNo={}", parcelId, vo.getTaskNo());
            } catch (NumberFormatException e) {
                log.warn("定时预推演地块ID非法：{}", part);
            }
        }
    }
}
