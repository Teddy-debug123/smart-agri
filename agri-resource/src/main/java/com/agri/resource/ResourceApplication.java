package com.agri.resource;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableAsync
@EnableScheduling
@EnableFeignClients(basePackages = {"com.agri.resource", "com.agri.suitability"})
@EnableDiscoveryClient
@MapperScan({
        "com.agri.resource.infrastructure.persistence.mapper",
        "com.agri.suitability.infrastructure.persistence.mapper"
})
@SpringBootApplication(scanBasePackages = "com.agri")
public class ResourceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ResourceApplication.class, args);
    }
}
