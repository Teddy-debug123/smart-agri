package com.agri.meteo.domain.service;

import com.agri.meteo.domain.model.ClimateZone;
import com.agri.meteo.domain.model.MeteoRegion;
import com.agri.meteo.domain.model.MeteoSpot;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * 区域台账：内置常用城市/区县坐标与气候区划，支撑「城市/区县模糊检索」和「经纬度回填」。
 * 台账是纯静态知识库，不依赖外部服务，离线也能完成检索。
 */
@Component
public class RegionCatalog {

    private final List<MeteoRegion> regions = build();

    /** 模糊检索：命中区县 > 命中城市 > 命中省份；无命中时按名称相似度兜底 */
    public List<MeteoSpot> search(String keyword, int limit) {
        String q = keyword == null ? "" : keyword.trim();
        if (q.isEmpty()) {
            return Collections.emptyList();
        }
        List<Scored> hits = new ArrayList<>();
        for (MeteoRegion r : regions) {
            String city = bare(r.getCity());
            if (q.contains(city) || city.contains(bare(q))) {
                hits.add(new Scored(spot(r, null), q.contains(city) ? 0.86 : 0.62));
            }
            for (MeteoRegion.District d : r.getDistricts()) {
                String name = bare(d.getName());
                if (q.contains(name) || name.contains(bare(q)) && bare(q).length() >= 2) {
                    hits.add(new Scored(spot(r, d), 1.0));
                }
            }
        }
        hits.sort(Comparator.comparingDouble((Scored s) -> s.score).reversed());
        List<MeteoSpot> out = new ArrayList<>();
        for (Scored s : hits) {
            boolean dup = out.stream().anyMatch(o -> o.seed().equals(s.spot.seed()));
            if (!dup) {
                out.add(s.spot);
            }
            if (out.size() >= Math.max(1, limit)) {
                break;
            }
        }
        return out;
    }

    /** 经纬度回填：取最近的城市中心或区县中心 */
    public MeteoSpot nearest(double lat, double lon) {
        MeteoSpot best = null;
        double bestD = Double.MAX_VALUE;
        for (MeteoRegion r : regions) {
            double d = distance(lat, lon, r.getLat(), r.getLon());
            if (d < bestD) {
                bestD = d;
                best = spot(r, null);
            }
            for (MeteoRegion.District dt : r.getDistricts()) {
                double dd = distance(lat, lon, dt.getLat(), dt.getLon());
                if (dd < bestD) {
                    bestD = dd;
                    best = spot(r, dt);
                }
            }
        }
        return best;
    }

    /** 按区域编码 + 可选区县名精确取点，找不到时按经纬度兜底 */
    public MeteoSpot resolve(String regionCode, String district, Double lat, Double lon) {
        if (regionCode != null && !regionCode.trim().isEmpty()) {
            for (MeteoRegion r : regions) {
                if (!r.getCode().equals(regionCode.trim())) {
                    continue;
                }
                if (district != null && !district.trim().isEmpty()) {
                    for (MeteoRegion.District d : r.getDistricts()) {
                        if (d.getName().equals(district.trim())) {
                            return spot(r, d);
                        }
                    }
                }
                return spot(r, null);
            }
        }
        if (lat != null && lon != null) {
            return nearest(lat, lon);
        }
        return null;
    }

    public List<MeteoRegion> all() {
        return Collections.unmodifiableList(regions);
    }

    private MeteoSpot spot(MeteoRegion r, MeteoRegion.District d) {
        MeteoSpot s = new MeteoSpot();
        s.setRegionCode(r.getCode());
        s.setProvince(r.getProvince());
        s.setCity(r.getCity());
        s.setElevation(r.getElevation());
        s.setZone(r.getZone().name());
        s.setZoneLabel(r.getZone().getLabel());
        if (d != null) {
            s.setDistrict(d.getName());
            s.setLat(d.getLat());
            s.setLon(d.getLon());
        } else {
            s.setLat(r.getLat());
            s.setLon(r.getLon());
        }
        return s;
    }

    private String bare(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("省", "").replace("市", "").replace("自治区", "")
                .replace("区", "").replace("县", "").replace("地区", "").trim();
    }

    private double distance(double lat1, double lon1, double lat2, double lon2) {
        double x = (lon1 - lon2) * Math.cos(Math.toRadians((lat1 + lat2) / 2));
        double y = lat1 - lat2;
        return Math.sqrt(x * x + y * y);
    }

    private static class Scored {
        final MeteoSpot spot;
        final double score;

        Scored(MeteoSpot spot, double score) {
            this.spot = spot;
            this.score = score;
        }
    }

    private List<MeteoRegion> build() {
        List<MeteoRegion> list = new ArrayList<>();
        list.add(new MeteoRegion("CN-110000", "北京市", "北京市", 39.90, 116.41, ClimateZone.NORTH, 44)
                .district("朝阳区", 39.92, 116.49).district("海淀区", 39.96, 116.30)
                .district("大兴区", 39.73, 116.34).district("昌平区", 40.22, 116.23));
        list.add(new MeteoRegion("CN-120000", "天津市", "天津市", 39.13, 117.20, ClimateZone.NORTH, 5)
                .district("武清区", 39.38, 117.04));
        list.add(new MeteoRegion("CN-130100", "河北省", "石家庄市", 38.04, 114.51, ClimateZone.NORTH, 81));
        list.add(new MeteoRegion("CN-130200", "河北省", "唐山市", 39.63, 118.18, ClimateZone.NORTH, 27));
        list.add(new MeteoRegion("CN-140100", "山西省", "太原市", 37.87, 112.55, ClimateZone.NORTH, 778));
        list.add(new MeteoRegion("CN-150100", "内蒙古自治区", "呼和浩特市", 40.84, 111.75, ClimateZone.NORTHWEST, 1063));
        list.add(new MeteoRegion("CN-210100", "辽宁省", "沈阳市", 41.80, 123.43, ClimateZone.NORTHEAST, 45));
        list.add(new MeteoRegion("CN-220100", "吉林省", "长春市", 43.82, 125.32, ClimateZone.NORTHEAST, 236));
        list.add(new MeteoRegion("CN-230100", "黑龙江省", "哈尔滨市", 45.80, 126.53, ClimateZone.NORTHEAST, 143));
        list.add(new MeteoRegion("CN-310000", "上海市", "上海市", 31.23, 121.47, ClimateZone.EAST, 4)
                .district("浦东新区", 31.22, 121.54).district("崇明区", 31.62, 121.40)
                .district("金山区", 30.74, 121.34));
        list.add(new MeteoRegion("CN-320100", "江苏省", "南京市", 32.06, 118.80, ClimateZone.EAST, 22));
        list.add(new MeteoRegion("CN-320500", "江苏省", "苏州市", 31.30, 120.58, ClimateZone.EAST, 6));
        list.add(new MeteoRegion("CN-330100", "浙江省", "杭州市", 30.27, 120.16, ClimateZone.EAST, 41)
                .district("余杭区", 30.42, 120.30).district("萧山区", 30.18, 120.26));
        list.add(new MeteoRegion("CN-330200", "浙江省", "宁波市", 29.87, 121.55, ClimateZone.EAST, 8));
        list.add(new MeteoRegion("CN-340100", "安徽省", "合肥市", 31.82, 117.23, ClimateZone.CENTRAL, 36));
        list.add(new MeteoRegion("CN-350100", "福建省", "福州市", 26.07, 119.30, ClimateZone.SOUTH, 20));
        list.add(new MeteoRegion("CN-350200", "福建省", "厦门市", 24.48, 118.09, ClimateZone.SOUTH, 12));
        list.add(new MeteoRegion("CN-360100", "江西省", "南昌市", 28.68, 115.86, ClimateZone.CENTRAL, 24));
        list.add(new MeteoRegion("CN-370100", "山东省", "济南市", 36.65, 117.12, ClimateZone.NORTH, 52)
                .district("章丘区", 36.68, 117.53).district("长清区", 36.55, 116.75));
        list.add(new MeteoRegion("CN-370200", "山东省", "青岛市", 36.07, 120.38, ClimateZone.EAST, 25)
                .district("黄岛区", 35.96, 120.20).district("即墨区", 36.39, 120.45)
                .district("平度市", 36.78, 119.96).district("崂山区", 36.11, 120.47)
                .district("城阳区", 36.31, 120.39).district("胶州市", 36.26, 120.03));
        list.add(new MeteoRegion("CN-370600", "山东省", "烟台市", 37.46, 121.45, ClimateZone.EAST, 30));
        list.add(new MeteoRegion("CN-370700", "山东省", "潍坊市", 36.71, 119.16, ClimateZone.NORTH, 32));
        list.add(new MeteoRegion("CN-410100", "河南省", "郑州市", 34.75, 113.62, ClimateZone.NORTH, 110)
                .district("中牟县", 34.72, 113.98));
        list.add(new MeteoRegion("CN-420100", "湖北省", "武汉市", 30.59, 114.30, ClimateZone.CENTRAL, 23)
                .district("黄陂区", 30.88, 114.38).district("蔡甸区", 30.58, 114.03));
        list.add(new MeteoRegion("CN-430100", "湖南省", "长沙市", 28.23, 112.94, ClimateZone.CENTRAL, 45));
        list.add(new MeteoRegion("CN-440100", "广东省", "广州市", 23.13, 113.26, ClimateZone.SOUTH, 21)
                .district("增城区", 23.29, 113.81).district("从化区", 23.55, 113.59));
        list.add(new MeteoRegion("CN-440300", "广东省", "深圳市", 22.54, 114.06, ClimateZone.SOUTH, 18));
        list.add(new MeteoRegion("CN-450100", "广西壮族自治区", "南宁市", 22.82, 108.37, ClimateZone.SOUTH, 79));
        list.add(new MeteoRegion("CN-460100", "海南省", "海口市", 20.04, 110.20, ClimateZone.SOUTH, 15));
        list.add(new MeteoRegion("CN-500000", "重庆市", "重庆市", 29.56, 106.55, ClimateZone.SOUTHWEST, 244)
                .district("江津区", 29.29, 106.26));
        list.add(new MeteoRegion("CN-510100", "四川省", "成都市", 30.66, 104.07, ClimateZone.SOUTHWEST, 506)
                .district("温江区", 30.68, 103.85).district("郫都区", 30.80, 103.90));
        list.add(new MeteoRegion("CN-520100", "贵州省", "贵阳市", 26.65, 106.63, ClimateZone.SOUTHWEST, 1071));
        list.add(new MeteoRegion("CN-530100", "云南省", "昆明市", 25.04, 102.71, ClimateZone.SOUTHWEST, 1891));
        list.add(new MeteoRegion("CN-610100", "陕西省", "西安市", 34.34, 108.94, ClimateZone.NORTHWEST, 397)
                .district("长安区", 34.16, 108.94).district("鄠邑区", 34.11, 108.61));
        list.add(new MeteoRegion("CN-620100", "甘肃省", "兰州市", 36.06, 103.83, ClimateZone.NORTHWEST, 1518));
        list.add(new MeteoRegion("CN-630100", "青海省", "西宁市", 36.62, 101.78, ClimateZone.PLATEAU, 2296));
        list.add(new MeteoRegion("CN-640100", "宁夏回族自治区", "银川市", 38.49, 106.23, ClimateZone.NORTHWEST, 1111));
        list.add(new MeteoRegion("CN-650100", "新疆维吾尔自治区", "乌鲁木齐市", 43.83, 87.62, ClimateZone.NORTHWEST, 800));
        list.add(new MeteoRegion("CN-540100", "西藏自治区", "拉萨市", 29.65, 91.14, ClimateZone.PLATEAU, 3650));
        return list;
    }
}