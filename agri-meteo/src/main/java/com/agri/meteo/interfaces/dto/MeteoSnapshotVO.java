package com.agri.meteo.interfaces.dto;

import com.agri.meteo.domain.model.MeteoSpot;
import com.agri.meteo.domain.model.WeatherPoint;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 区域气象快照：实况 + 历史 + 未来预报 + 7 日，一次请求供页面首屏使用
 */
@Data
@Schema(description = "区域气象快照")
public class MeteoSnapshotVO {

    private MeteoSpot region;
    private WeatherPoint current;
    private List<WeatherPoint> history;
    private List<WeatherPoint> forecast;
    private List<MeteoDailyVO> daily;
    @Schema(description = "未来 24h 概览：最高温/最低温/降水合计/平均云量/最大风速/降雨时段数")
    private Brief brief;
    private boolean simulated = true;
    private boolean degrade;
    private String note;

    @Data
    @Schema(description = "未来 24h 气象概览")
    public static class Brief {
        private double maxTemp;
        private double minTemp;
        private double sumPrecip;
        private double meanCloud;
        private double maxWind;
        private int rainHours;
        private int sunshineHours;
        private String confidence;
        private String confidenceLabel;
        private String headline;
    }
}