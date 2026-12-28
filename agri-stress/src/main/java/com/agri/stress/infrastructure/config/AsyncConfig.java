package com.agri.stress.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * 实时诊断异步线程池
 */
@Configuration
public class AsyncConfig {

    @Bean("stressExecutor")
    public ThreadPoolTaskExecutor stressExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(8);
        executor.setQueueCapacity(500);
        executor.setThreadNamePrefix("stress-async-");
        executor.initialize();
        return executor;
    }
}
