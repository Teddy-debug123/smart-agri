package com.agri.meteo.interfaces.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 7 日逐日气象简卡
 */
@Data
@Schema(description = "逐日气象")
public class MeteoDailyVO {

    private String date;
    private String weekday;
    private String label;
    private double tempMax;
    private double tempMin;
    private double humidity;
    private double precip;
    private double precipProb;
    private double windMax;
    private String windDirText;
    private double cloud;
    private double uv;
    private int sunshineHours;
    @Schema(description = "图标名，对应前端 Icon 组件：sun / cloud / rain")
    private String icon;
    private String text;
    private String confidence;
    private String confidenceLabel;
    private String source;
}