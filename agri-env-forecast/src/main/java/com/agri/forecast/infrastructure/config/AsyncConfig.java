package com.agri.forecast.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * 推演异步线程池：批量地块并行推演 + 限流隔离
 */
@Configuration
public class AsyncConfig {

    @Bean("forecastExecutor")
    public ThreadPoolTaskExecutor forecastExecutor(ForecastProperties properties) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(Math.max(1, properties.getMaxConcurrency()));
        executor.setMaxPoolSize(Math.max(2, properties.getMaxConcurrency() * 2));
        executor.setQueueCapacity(properties.getQueueCapacity());
        executor.setThreadNamePrefix("forecast-async-");
        executor.initialize();
        return executor;
    }
}
