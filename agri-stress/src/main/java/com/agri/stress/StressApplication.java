package com.agri.stress;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableAsync
@EnableScheduling
@EnableFeignClients
@EnableDiscoveryClient
@MapperScan("com.agri.stress.infrastructure.persistence.mapper")
@SpringBootApplication(scanBasePackages = "com.agri")
public class StressApplication {

    public static void main(String[] args) {
        SpringApplication.run(StressApplication.class, args);
    }
}
