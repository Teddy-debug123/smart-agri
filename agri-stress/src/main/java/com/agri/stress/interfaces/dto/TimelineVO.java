package com.agri.stress.interfaces.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 时序画布数据：多通道历史曲线 + 胁迫色带 + 生效阈值
 */
@Data
@Schema(description = "胁迫时序画布数据")
public class TimelineVO {

    private Long parcelId;
    private String cropName;
    private String growthStage;
    /** 最新采集时刻（当前时刻锚点） */
    private LocalDateTime anchor;
    private LocalDateTime windowStart;
    private LocalDateTime windowEnd;
    private Map<String, Double> thresholds;
    /** metricCode -> [{t, v}] */
    private List<Channel> channels;
    private List<Band> bands;
    private DiagnosisVO latest;

    @Data
    public static class Channel {
        private String metricCode;
        private String metricName;
        private String unit;
        private List<Point> points;
    }

    @Data
    public static class Point {
        private LocalDateTime t;
        private Double v;
        private Long id;

        public Point(LocalDateTime t, Double v, Long id) {
            this.t = t;
            this.v = v;
            this.id = id;
        }
    }

    @Data
    public static class Band {
        private String stressType;
        private String stressLevel;
        private LocalDateTime start;
        private LocalDateTime end;
    }
}
