package com.agri.forecast.infrastructure.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.stereotype.Component;

/**
 * 推演参数：模型步长、并发、气象源与置信度分段，全部托管 Nacos 配置中心
 */
@Data
@RefreshScope
@Component
@ConfigurationProperties(prefix = "agri.forecast")
public class ForecastProperties {

    private int historyHours = 24;
    private int stepMinutes = 60;
    private int maxConcurrency = 2;
    private int queueCapacity = 200;
    private boolean autoRunEnabled = true;
    private String autoRunCron = "0 0/30 * * * ?";
    private String autoRunParcels = "1,3";
    private int autoRunHorizon = 24;
    private int retentionDays = 30;
    private Weather weather = new Weather();
    private Confidence confidence = new Confidence();
    private Sentinel sentinel = new Sentinel();

    @Data
    public static class Weather {
        private String url = "";
        private int timeoutMs = 2500;
    }

    @Data
    public static class Confidence {
        private int highHours = 6;
        private int mediumHours = 12;
    }

    @Data
    public static class Sentinel {
        private double flowQps = 20;
    }
}
