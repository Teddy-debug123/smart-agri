package com.agri.meteo.domain.model;

import lombok.Data;

@Data
public class MeteoSpot {

    private String regionCode;
    private String province;
    private String city;

    private String district;
    private double lat;
    private double lon;
    private String zone;
    private String zoneLabel;
    private int elevation;

    public String displayName() {
        return district == null || district.isEmpty() ? city : city + " · " + district;
    }

    public String seed() {
        return regionCode + "|" + (district == null ? "" : district);
    }
}
