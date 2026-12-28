package com.agri.resource.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/**
 * 异步任务线程池（事件分发、归档不影响主请求）
 */
@Configuration
public class AsyncConfig {

    @Bean("resourceExecutor")
    public ThreadPoolTaskExecutor resourceExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(6);
        executor.setQueueCapacity(200);
        executor.setThreadNamePrefix("resource-async-");
        executor.initialize();
        return executor;
    }

    @Bean("resourceScheduler")
    public ThreadPoolTaskScheduler resourceScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(2);
        scheduler.setThreadNamePrefix("resource-sched-");
        scheduler.initialize();
        return scheduler;
    }
}
