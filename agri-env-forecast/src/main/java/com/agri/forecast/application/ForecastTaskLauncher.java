package com.agri.forecast.application;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * 推演任务异步启动器：把任务放入独立线程池执行，避免请求线程阻塞
 */
@Component
public class ForecastTaskLauncher {

    private final ForecastCommandService commandService;

    public ForecastTaskLauncher(ForecastCommandService commandService) {
        this.commandService = commandService;
    }

    @Async("forecastExecutor")
    public void launch(Long taskId) {
        commandService.execute(taskId);
    }
}
