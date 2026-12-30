package com.agri.meteo.domain.model;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class MeteoRegion {

    private String code;
    private String province;
    private String city;
    private double lat;
    private double lon;
    private ClimateZone zone;
    private int elevation;

    private List<District> districts = new ArrayList<>();

    public MeteoRegion() {
    }

    public MeteoRegion(String code, String province, String city, double lat, double lon,
                       ClimateZone zone, int elevation) {
        this.code = code;
        this.province = province;
        this.city = city;
        this.lat = lat;
        this.lon = lon;
        this.zone = zone;
        this.elevation = elevation;
    }

    public MeteoRegion district(String name, double dLat, double dLon) {
        this.districts.add(new District(name, dLat, dLon));
        return this;
    }

    @Data
    public static class District {
        private String name;
        private double lat;
        private double lon;

        public District(String name, double lat, double lon) {
            this.name = name;
            this.lat = lat;
            this.lon = lon;
        }
    }
}
