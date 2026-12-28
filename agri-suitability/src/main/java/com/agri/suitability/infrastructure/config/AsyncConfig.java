package com.agri.suitability.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/**
 * 异步评估线程池
 */
@Configuration
public class AsyncConfig {

    @Bean("suitabilityExecutor")
    public ThreadPoolTaskExecutor suitabilityExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(6);
        executor.setQueueCapacity(200);
        executor.setThreadNamePrefix("suitability-async-");
        executor.initialize();
        return executor;
    }

    @Bean("suitabilityScheduler")
    public ThreadPoolTaskScheduler suitabilityScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(2);
        scheduler.setThreadNamePrefix("suitability-sched-");
        scheduler.initialize();
        return scheduler;
    }
}
