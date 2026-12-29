package com.agri.meteo.domain.model;

import lombok.Data;

/**
 * 单个时刻的气象观测/预报点：室内传感器没有的室外边界量都在这里
 */
@Data
public class WeatherPoint {

    /** yyyy-MM-dd HH:mm:ss */
    private String time;

    /** 气温 ℃ */
    private double temp;
    /** 相对湿度 % */
    private double humidity;
    /** 风速 m/s */
    private double windSpeed;
    /** 风向角度 0-360，0 为正北 */
    private int windDir;
    /** 风向文字：北风/东北风… */
    private String windDirText;
    /** 风力等级（蒲福风级） */
    private int windScale;
    /** 云量 % */
    private double cloud;
    /** 降水量 mm/h */
    private double precip;
    /** 降水概率 % */
    private double precipProb;
    /** 紫外线指数 */
    private double uv;
    /** 露点温度 ℃ */
    private double dew;
    /** 室外光照 lux（由辐照度换算，用于与室内光照同轴对比） */
    private double light;
    /** 是否处于有效日照时段 */
    private boolean sunshine;
    /** 气压 hPa */
    private double pressure;

    /** 预报上下界，实况点为 null */
    private Double lowerBound;
    private Double upperBound;

    /** 可信度档位：AUTHORITATIVE / COMMERCIAL / CACHE */
    private String confidence;
    private String confidenceLabel;
    private String source;
}