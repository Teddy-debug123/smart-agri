package com.agri.suitability.application;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.annotation.PreDestroy;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * 地块重算防抖调度器：同一地块在窗口期内的事件合并，仅触发一次最新基线评估
 */
@Slf4j
@Component
public class ParcelRecalcDispatcher {

    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "parcel-recalc-dispatcher");
        t.setDaemon(true);
        return t;
    });
    private final Map<Long, ScheduledFuture<?>> pending = new ConcurrentHashMap<>();
    private final AssessmentCommandService assessmentCommandService;

    @Value("${agri.suitability.event.debounce-ms:1500}")
    private long debounceMs;

    public ParcelRecalcDispatcher(AssessmentCommandService assessmentCommandService) {
        this.assessmentCommandService = assessmentCommandService;
    }

    public void schedule(Long parcelId, String reason) {
        pending.compute(parcelId, (id, existing) -> {
            if (existing != null && !existing.isDone()) {
                existing.cancel(false);
            }
            return scheduler.schedule(() -> {
                pending.remove(id);
                try {
                    log.info("触发事件驱动自动重算 parcelId={}, reason={}", id, reason);
                    assessmentCommandService.evaluate(id, null, "EVENT", false, null);
                } catch (Exception e) {
                    log.error("事件驱动自动重算失败 parcelId={}, err={}", id, e.getMessage());
                }
            }, debounceMs, TimeUnit.MILLISECONDS);
        });
    }

    @PreDestroy
    public void shutdown() {
        scheduler.shutdownNow();
    }
}
