package com.agri.meteo.infrastructure.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "agri.meteo")
public class MeteoProperties {

    private String provider = "synthetic";
    private int historyHours = 72;
    private int forecastHours = 72;

    private int cacheAfterHours = 24;
    private String seedSalt = "smart-agri";
    private String url = "";
    private int timeoutMs = 2500;
}
