package com.agri.meteo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * 区域气象中台微服务启动类（无数据库依赖，纯计算服务）
 */
@EnableDiscoveryClient
@SpringBootApplication(scanBasePackages = "com.agri.meteo")
public class MeteoApplication {

    public static void main(String[] args) {
        SpringApplication.run(MeteoApplication.class, args);
    }
}