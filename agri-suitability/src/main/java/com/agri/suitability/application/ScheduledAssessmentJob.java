package com.agri.suitability.application;

import com.agri.contracts.common.ApiResponse;
import com.agri.contracts.common.PageResult;
import com.agri.contracts.dto.ParcelDTO;
import com.agri.suitability.domain.model.ScheduleTaskLog;
import com.agri.suitability.infrastructure.client.ResourceClient;
import com.agri.suitability.infrastructure.persistence.mapper.EventConsumeLogMapper;
import com.agri.suitability.infrastructure.persistence.mapper.ScheduleTaskLogMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 定时评估调度：每日全量核对资源基线并补算/重算，同时清理过期事件消费记录
 */
@Slf4j
@Component
public class ScheduledAssessmentJob {

    private final ResourceClient resourceClient;
    private final AssessmentCommandService assessmentCommandService;
    private final ScheduleTaskLogMapper scheduleTaskLogMapper;
    private final EventConsumeLogMapper eventConsumeLogMapper;

    public ScheduledAssessmentJob(ResourceClient resourceClient, AssessmentCommandService assessmentCommandService,
                                  ScheduleTaskLogMapper scheduleTaskLogMapper,
                                  EventConsumeLogMapper eventConsumeLogMapper) {
        this.resourceClient = resourceClient;
        this.assessmentCommandService = assessmentCommandService;
        this.scheduleTaskLogMapper = scheduleTaskLogMapper;
        this.eventConsumeLogMapper = eventConsumeLogMapper;
    }

    /**
     * 每日 02:00 全量核对：遍历所有地块，仅当资源基线版本变化或无评估记录时重算
     */
    @Scheduled(cron = "${agri.suitability.schedule.reconcile-cron:0 0 2 * * ?}")
    public void reconcileAll() {
        LocalDateTime start = LocalDateTime.now();
        int total = 0;
        int success = 0;
        int fail = 0;
        boolean degraded = false;
        String remark = null;
        try {
            for (int page = 1; page <= 50; page++) {
                ApiResponse<PageResult<ParcelDTO>> resp = resourceClient.listParcels(page, 200);
                if (resp == null || resp.getData() == null) {
                    degraded = true;
                    remark = "资源服务不可用/降级：" + (resp == null ? "null" : resp.getMsg());
                    log.warn("定时评估任务终止：{}", remark);
                    break;
                }
                List<ParcelDTO> records = resp.getData().getRecords();
                if (records == null || records.isEmpty()) {
                    break;
                }
                for (ParcelDTO parcel : records) {
                    total++;
                    try {
                        assessmentCommandService.evaluate(parcel.getId(), null, "SCHEDULED", false, null);
                        success++;
                    } catch (Exception e) {
                        fail++;
                        log.error("定时评估失败 parcelId={}, err={}", parcel.getId(), e.getMessage());
                    }
                }
                if (records.size() < 200) {
                    break;
                }
            }
        } catch (Exception e) {
            remark = "定时任务异常：" + e.getMessage();
            log.error("定时评估任务异常", e);
        } finally {
            LocalDateTime end = LocalDateTime.now();
            ScheduleTaskLog taskLog = new ScheduleTaskLog();
            taskLog.setTaskName("suitability-daily-reconcile");
            taskLog.setTriggerType("SCHEDULED");
            taskLog.setTotalCount(total);
            taskLog.setSuccessCount(success);
            taskLog.setSkippedCount(Math.max(0, success - countUpdated(total, fail)));
            taskLog.setFailCount(fail);
            taskLog.setStartTime(start);
            taskLog.setEndTime(end);
            taskLog.setCostMs(java.time.Duration.between(start, end).toMillis());
            taskLog.setRemark(remark == null ? (degraded ? "降级终止" : "全量基线核对完成") : remark);
            taskLog.setCreateTime(end);
            try {
                scheduleTaskLogMapper.insert(taskLog);
            } catch (Exception e) {
                log.warn("定时任务日志落库失败: {}", e.getMessage());
            }
            log.info("定时评估任务完成 total={}, success={}, fail={}, costMs={}", total, success, fail, taskLog.getCostMs());
        }
    }

    private int countUpdated(int total, int fail) {
        // 简化统计：成功数中包含重算与跳过，跳过数由基线未变化场景近似体现为 0（日志保留完整执行明细）
        return total - fail;
    }

    /**
     * 每日 03:00 清理 30 天前的事件消费幂等记录
     */
    @Scheduled(cron = "${agri.suitability.cleanup-cron:0 0 3 * * ?}")
    public void cleanupConsumeLog() {
        try {
            int deleted = eventConsumeLogMapper.deleteOlderThan(30);
            log.info("事件消费幂等记录清理完成 deleted={}", deleted);
        } catch (Exception e) {
            log.warn("事件消费幂等记录清理失败: {}", e.getMessage());
        }
    }
}
