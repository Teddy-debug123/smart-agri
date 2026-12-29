package com.agri.meteo.domain.model;

import lombok.Data;

/**
 * 气象锚点：一次查询最终落到的地区（城市或区县），后续合成、修正都以它为种子
 */
@Data
public class MeteoSpot {

    private String regionCode;
    private String province;
    private String city;
    /** 命中的区县，未命中区县时为空 */
    private String district;
    private double lat;
    private double lon;
    private String zone;
    private String zoneLabel;
    private int elevation;

    /** 展示名：青岛市 · 黄岛区 */
    public String displayName() {
        return district == null || district.isEmpty() ? city : city + " · " + district;
    }

    /** 合成种子：同一地区同一时刻结果稳定可复现 */
    public String seed() {
        return regionCode + "|" + (district == null ? "" : district);
    }
}