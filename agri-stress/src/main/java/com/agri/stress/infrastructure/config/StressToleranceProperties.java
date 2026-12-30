package com.agri.stress.infrastructure.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Data
@RefreshScope
@Component
@ConfigurationProperties(prefix = "agri.stress")
public class StressToleranceProperties {

    private int realtimeLookbackHours = 6;

    private int retroMaxHours = 168;

    private int mqDebounceSeconds = 60;

    private double dirtyMaxJumpRatio = 0.6;

    private int dirtyMinValidSamples = 3;

    private boolean autoScanEnabled = true;
    private String autoScanCron = "0 */5 * * * ?";

    private String scanParcelIds = "1,2,3,4";

    private boolean degradeToThreshold = true;
    private Sentinel sentinel = new Sentinel();

    private List<ToleranceProfile> toleranceProfiles = new ArrayList<>();

    @Data
    public static class Sentinel {
        private double flowQps = 30;
    }

    @Data
    public static class ToleranceProfile {
        private String crop;
        private String stage = "DEFAULT";
        private double heatHigh = 32;
        private int heatWarnMinutes = 45;
        private int heatSevereMinutes = 120;
        private double droughtLow = 40;
        private int droughtWarnMinutes = 60;
        private int droughtSevereMinutes = 180;
        private double highLight = 60000;
        private int highLightWarnMinutes = 60;
        private int highLightSevereMinutes = 180;
        private double lowLight = 8000;
        private int lowLightWarnMinutes = 120;
        private int lowLightSevereMinutes = 300;
        private double humidHigh = 88;
        private int humidWarnMinutes = 45;
        private int humidSevereMinutes = 90;
    }
}
