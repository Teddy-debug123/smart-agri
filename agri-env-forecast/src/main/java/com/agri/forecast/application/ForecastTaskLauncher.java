package com.agri.forecast.application;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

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
