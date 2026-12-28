package com.agri.suitability;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 农业适宜性评估微服务启动类
 */
@EnableAsync
@EnableScheduling
@EnableFeignClients
@EnableDiscoveryClient
@MapperScan("com.agri.suitability.infrastructure.persistence.mapper")
@SpringBootApplication(scanBasePackages = "com.agri")
public class SuitabilityApplication {

    public static void main(String[] args) {
        SpringApplication.run(SuitabilityApplication.class, args);
    }
}
