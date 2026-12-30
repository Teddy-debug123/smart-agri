package com.agri.meteo.domain.model;

import lombok.Data;

@Data
public class WeatherPoint {

    private String time;

    private double temp;

    private double humidity;

    private double windSpeed;

    private int windDir;

    private String windDirText;

    private int windScale;

    private double cloud;

    private double precip;

    private double precipProb;

    private double uv;

    private double dew;

    private double light;

    private boolean sunshine;

    private double pressure;

    private Double lowerBound;
    private Double upperBound;

    private String confidence;
    private String confidenceLabel;
    private String source;
}
