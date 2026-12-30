package com.agri.meteo.domain.model;

public enum ClimateZone {

    NORTH("华北平原", 13.0, 13.0, 6.5, 58, 3.0, 0.80, 6.0, 42),
    NORTHEAST("东北平原", 6.0, 17.0, 7.5, 60, 3.2, 0.90, 5.0, 45),
    EAST("华东沿海", 16.5, 11.0, 5.0, 72, 3.6, 1.10, 5.8, 55),
    CENTRAL("华中内陆", 16.0, 12.5, 5.5, 70, 2.6, 1.00, 5.8, 52),
    SOUTH("华南湿热", 22.5, 7.5, 4.5, 78, 3.0, 1.40, 7.2, 62),
    SOUTHWEST("西南山地", 16.0, 9.0, 5.0, 74, 2.0, 1.20, 5.0, 65),
    NORTHWEST("西北干旱", 10.0, 15.0, 8.5, 42, 3.4, 0.45, 6.5, 32),
    PLATEAU("青藏高原", 7.0, 9.0, 9.0, 46, 3.6, 0.40, 8.6, 40);

    private final String label;

    private final double meanTemp;

    private final double seasonAmp;

    private final double diurnalAmp;

    private final double humidityBase;

    private final double windBase;

    private final double precipScale;

    private final double uvBase;

    private final double cloudBase;

    ClimateZone(String label, double meanTemp, double seasonAmp, double diurnalAmp, double humidityBase,
                double windBase, double precipScale, double uvBase, double cloudBase) {
        this.label = label;
        this.meanTemp = meanTemp;
        this.seasonAmp = seasonAmp;
        this.diurnalAmp = diurnalAmp;
        this.humidityBase = humidityBase;
        this.windBase = windBase;
        this.precipScale = precipScale;
        this.uvBase = uvBase;
        this.cloudBase = cloudBase;
    }

    public String getLabel() {
        return label;
    }

    public double getMeanTemp() {
        return meanTemp;
    }

    public double getSeasonAmp() {
        return seasonAmp;
    }

    public double getDiurnalAmp() {
        return diurnalAmp;
    }

    public double getHumidityBase() {
        return humidityBase;
    }

    public double getWindBase() {
        return windBase;
    }

    public double getPrecipScale() {
        return precipScale;
    }

    public double getUvBase() {
        return uvBase;
    }

    public double getCloudBase() {
        return cloudBase;
    }
}
