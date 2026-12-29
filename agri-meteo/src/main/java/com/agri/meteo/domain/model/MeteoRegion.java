package com.agri.meteo.domain.model;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 气象区域：城市 + 下属区县，携带经纬度、海拔与气候区划
 */
@Data
public class MeteoRegion {

    /** 区域编码，形如 CN-370200 */
    private String code;
    private String province;
    private String city;
    private double lat;
    private double lon;
    private ClimateZone zone;
    private int elevation;
    /** 下属区县（可空），用于「城市/区县」模糊检索与经纬度回填 */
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