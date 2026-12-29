package com.agri.meteo.interfaces.dto;

import com.agri.meteo.domain.model.MeteoSpot;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 大田气象驱动样本：把区域气象换算成 TEMP/HUMIDITY/SOIL_MOISTURE/LIGHT 四类样本，
 * 直接投喂 agri-stress 累积胁迫模型（露天大田无本地传感器）。
 */
@Data
@Schema(description = "区域气象驱动的大田胁迫样本")
public class FieldSeriesVO {

    private MeteoSpot region;
    private int hours;
    private String anchor;
    @Schema(description = "土壤墒情估算说明")
    private String soilModel;
    @Schema(description = "无本地传感器，结果仅作参考")
    private String note;
    private boolean simulated = true;
    private boolean degrade;
    private PercentileSummary summary;
    @Schema(description = "样本序列，可直接提交 /api/v1/stress/diagnose/adhoc")
    private List<Sample> samples;
    @Schema(description = "同时序宽表，便于折线绘制")
    private List<Row> rows;

    @Data
    @Schema(description = "四指标样本点")
    public static class Sample {
        private String time;
        private String metricCode;
        private double value;

        public Sample(String time, String metricCode, double value) {
            this.time = time;
            this.metricCode = metricCode;
            this.value = value;
        }
    }

    @Data
    @Schema(description = "同一时刻四指标宽表行")
    public static class Row {
        private String time;
        private double temp;
        private double humidity;
        private double soilMoisture;
        private double light;
        private double precip;
        private double windSpeed;
    }

    @Data
    @Schema(description = "窗口区间统计")
    public static class PercentileSummary {
        private double tempMax;
        private double tempMin;
        private double humidityMean;
        private double soilMin;
        private double soilMean;
        private double lightMax;
        private double precipSum;
    }
}