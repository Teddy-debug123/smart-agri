package com.agri.stress.infrastructure.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 胁迫模型参数：全部托管 Nacos 配置中心（agri-stress.yaml），支持热刷新，改参数无需重新打包
 */
@Data
@RefreshScope
@Component
@ConfigurationProperties(prefix = "agri.stress")
public class StressToleranceProperties {

    /** 实时诊断回溯小时数 */
    private int realtimeLookbackHours = 6;
    /** 回溯复盘最大跨度小时数 */
    private int retroMaxHours = 168;
    /** 同一地块事件合并窗口（秒） */
    private int mqDebounceSeconds = 60;
    /** 脏数据：相邻样本跳变比例上限 */
    private double dirtyMaxJumpRatio = 0.6;
    /** 脏数据：判定可信所需最少有效样本 */
    private int dirtyMinValidSamples = 3;
    /** 自动巡检开关与频率 */
    private boolean autoScanEnabled = true;
    private String autoScanCron = "0 */5 * * * ?";
    /** 自动巡检的地块列表（逗号分隔，按需在 Nacos 调整） */
    private String scanParcelIds = "1,2,3,4";
    /** 依赖不可用时回退传统阈值告警 */
    private boolean degradeToThreshold = true;
    private Sentinel sentinel = new Sentinel();
    /** 作物耐受参数（可覆盖内置默认值） */
    private List<ToleranceProfile> toleranceProfiles = new ArrayList<>();

    @Data
    public static class Sentinel {
        private double flowQps = 30;
    }

    /**
     * 单作物单生育期的耐受参数（扁平字段，便于 Nacos YAML 列表绑定）
     */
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
