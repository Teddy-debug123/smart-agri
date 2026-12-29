package com.agri.meteo.infrastructure.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 气象中台参数：窗口长度、可信度切换门槛、合成种子盐与真实源适配位
 */
@Data
@Component
@ConfigurationProperties(prefix = "agri.meteo")
public class MeteoProperties {

    /** synthetic=内置算法合成源；http=预留真实气象 API */
    private String provider = "synthetic";
    private int historyHours = 72;
    private int forecastHours = 72;
    /** 超过该小时数的预报降为「缓存兜底」档 */
    private int cacheAfterHours = 24;
    private String seedSalt = "smart-agri";
    private String url = "";
    private int timeoutMs = 2500;
}