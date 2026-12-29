package com.agri.meteo.application;

import com.agri.contracts.common.ErrorCode;
import com.agri.contracts.exception.ApiException;
import com.agri.meteo.domain.model.Confidence;
import com.agri.meteo.domain.model.MeteoSpot;
import com.agri.meteo.domain.model.WeatherPoint;
import com.agri.meteo.domain.service.RegionCatalog;
import com.agri.meteo.domain.service.SyntheticWeatherEngine;
import com.agri.meteo.infrastructure.config.MeteoProperties;
import com.agri.meteo.interfaces.dto.FieldSeriesVO;
import com.agri.meteo.interfaces.dto.MeteoDailyVO;
import com.agri.meteo.interfaces.dto.MeteoSeriesVO;
import com.agri.meteo.interfaces.dto.MeteoSnapshotVO;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 气象查询服务：实况、历史、预报、逐日、快照与大田样本换算
 */
@Service
public class MeteoQueryService {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final String[] WEEK = {"周一", "周二", "周三", "周四", "周五", "周六", "周日"};
    private static final String SIM_NOTE = "内置合成气象源：同一地区同一时刻结果稳定可复现，标注可信度仅作边界参考";

    private final RegionCatalog catalog;
    private final SyntheticWeatherEngine engine;
    private final MeteoProperties props;

    public MeteoQueryService(RegionCatalog catalog, SyntheticWeatherEngine engine, MeteoProperties properties) {
        this.catalog = catalog;
        this.engine = engine;
        this.props = properties;
    }

    /** 区域检索：有经纬度时直接回填最近区域，否则按地名模糊匹配 */
    public List<MeteoSpot> resolve(String q, Double lat, Double lon, int limit) {
        if (lat != null && lon != null) {
            List<MeteoSpot> list = new ArrayList<>();
            list.add(catalog.nearest(lat, lon));
            return list;
        }
        if (q == null || q.trim().isEmpty()) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "请输入城市/区县名称，或提供经纬度");
        }
        List<MeteoSpot> hits = catalog.search(q, limit);
        if (hits.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "未匹配到该地区，可尝试输入地级市名称或直接填写经纬度");
        }
        return hits;
    }

    public MeteoSpot requireSpot(String regionCode, String district, Double lat, Double lon) {
        MeteoSpot spot = catalog.resolve(regionCode, district, lat, lon);
        if (spot == null) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "无法解析气象区域：请提供区域编码或经纬度");
        }
        return spot;
    }

    public MeteoSeriesVO history(MeteoSpot spot, int hours) {
        int h = hours <= 0 ? 48 : Math.min(hours, props.getHistoryHours());
        List<WeatherPoint> pts = engine.history(spot, LocalDateTime.now(), h);
        return series(spot, "HISTORY", h, pts, Confidence.AUTHORITATIVE);
    }

    public MeteoSeriesVO forecast(MeteoSpot spot, int hours) {
        int h = hours <= 0 ? 24 : Math.min(hours, props.getForecastHours());
        List<WeatherPoint> pts = engine.forecast(spot, LocalDateTime.now(), h);
        Confidence c = h > props.getCacheAfterHours() ? Confidence.CACHE : Confidence.COMMERCIAL;
        return series(spot, "FORECAST", h, pts, c);
    }

    private MeteoSeriesVO series(MeteoSpot spot, String kind, int hours, List<WeatherPoint> pts, Confidence c) {
        MeteoSeriesVO vo = new MeteoSeriesVO();
        vo.setRegion(spot);
        vo.setKind(kind);
        vo.setHours(hours);
        vo.setAnchor(pts.get(pts.size() - 1).getTime());
        vo.setConfidence(c.name());
        vo.setConfidenceLabel(c.getLabel());
        vo.setSource(c.getSource());
        vo.setNote(SIM_NOTE);
        vo.setPoints(pts);
        return vo;
    }

    /** 逐日气象：按天聚合逐小时合成值，越往后可信度越低 */
    public List<MeteoDailyVO> daily(MeteoSpot spot, int days) {
        int n = Math.max(1, Math.min(days, 10));
        LocalDateTime anchor = LocalDateTime.now();
        LocalDate today = anchor.toLocalDate();
        List<MeteoDailyVO> list = new ArrayList<>();
        for (int d = 0; d < n; d++) {
            LocalDate date = today.plusDays(d);
            double maxT = -999;
            double minT = 999;
            double hum = 0;
            double cloud = 0;
            double precip = 0;
            double prob = 0;
            double wind = 0;
            double uv = 0;
            int sun = 0;
            for (int hh = 0; hh < 24; hh++) {
                WeatherPoint p = engine.point(spot, date.atTime(hh, 0));
                maxT = Math.max(maxT, p.getTemp());
                minT = Math.min(minT, p.getTemp());
                hum += p.getHumidity();
                cloud += p.getCloud();
                precip += p.getPrecip();
                prob = Math.max(prob, p.getPrecipProb());
                wind = Math.max(wind, p.getWindSpeed());
                uv = Math.max(uv, p.getUv());
                if (p.isSunshine()) {
                    sun++;
                }
            }
            Confidence c = d <= 2 ? Confidence.COMMERCIAL : Confidence.CACHE;
            MeteoDailyVO vo = new MeteoDailyVO();
            vo.setDate(date.toString());
            vo.setWeekday(WEEK[date.getDayOfWeek().getValue() - 1]);
            vo.setLabel(d == 0 ? "今天" : d == 1 ? "明天" : vo.getWeekday());
            vo.setTempMax(round(maxT, 1));
            vo.setTempMin(round(minT, 1));
            vo.setHumidity(round(hum / 24, 1));
            vo.setPrecip(round(precip, 1));
            vo.setPrecipProb(round(prob, 1));
            vo.setWindMax(round(wind, 1));
            vo.setWindDirText(engine.point(spot, date.atTime(14, 0)).getWindDirText());
            vo.setCloud(round(cloud / 24, 1));
            vo.setUv(round(uv, 1));
            vo.setSunshineHours(sun);
            vo.setConfidence(c.name());
            vo.setConfidenceLabel(c.getLabel());
            vo.setSource(c.getSource());
            if (precip >= 5) {
                vo.setIcon("cloud-rain");
                vo.setText("小到中雨");
            } else if (precip >= 0.2) {
                vo.setIcon("cloud-rain");
                vo.setText("零星小雨");
            } else if (cloud / 24 >= 65) {
                vo.setIcon("cloud");
                vo.setText("多云转阴");
            } else {
                vo.setIcon("sun");
                vo.setText("晴到少云");
            }
            list.add(vo);
        }
        return list;
    }

    /** 首屏快照：实况 + 48h 历史 + 24h 预报 + 7 日 */
    public MeteoSnapshotVO snapshot(MeteoSpot spot, int historyHours, int forecastHours, int days) {
        MeteoSnapshotVO vo = new MeteoSnapshotVO();
        List<WeatherPoint> his = engine.history(spot, LocalDateTime.now(), historyHours <= 0 ? 48 : historyHours);
        List<WeatherPoint> fc = engine.forecast(spot, LocalDateTime.now(), forecastHours <= 0 ? 24 : forecastHours);
        vo.setRegion(spot);
        vo.setCurrent(his.get(his.size() - 1));
        vo.setHistory(his);
        vo.setForecast(fc);
        vo.setDaily(daily(spot, days <= 0 ? 7 : days));
        vo.setBrief(brief(fc));
        vo.setNote(SIM_NOTE);
        return vo;
    }

    private MeteoSnapshotVO.Brief brief(List<WeatherPoint> fc) {
        MeteoSnapshotVO.Brief b = new MeteoSnapshotVO.Brief();
        double maxT = -999;
        double minT = 999;
        double rain = 0;
        double cloud = 0;
        double wind = 0;
        int rainHours = 0;
        int sun = 0;
        for (WeatherPoint p : fc) {
            maxT = Math.max(maxT, p.getTemp());
            minT = Math.min(minT, p.getTemp());
            rain += p.getPrecip();
            cloud += p.getCloud();
            wind = Math.max(wind, p.getWindSpeed());
            if (p.getPrecip() >= 0.1) {
                rainHours++;
            }
            if (p.isSunshine()) {
                sun++;
            }
        }
        int n = Math.max(1, fc.size());
        WeatherPoint last = fc.get(fc.size() - 1);
        b.setMaxTemp(round(maxT, 1));
        b.setMinTemp(round(minT, 1));
        b.setSumPrecip(round(rain, 1));
        b.setMeanCloud(round(cloud / n, 1));
        b.setMaxWind(round(wind, 1));
        b.setRainHours(rainHours);
        b.setSunshineHours(sun);
        b.setConfidence(last.getConfidence());
        b.setConfidenceLabel(last.getConfidenceLabel());
        if (rain >= 3) {
            b.setHeadline(String.format("未来 %dh 有降雨过程，累计 %.1fmm，共 %d 个小时段", fc.size(), rain, rainHours));
        } else if (wind >= 10.8) {
            b.setHeadline(String.format("未来 %dh 风力偏大，阵风 %.1fm/s，注意棚膜与卷帘", fc.size(), wind));
        } else if (cloud / n >= 65) {
            b.setHeadline(String.format("未来 %dh 以阴天为主，平均云量 %.0f%%，光照偏弱", fc.size(), cloud / n));
        } else {
            b.setHeadline(String.format("未来 %dh 天气平稳，最高温 %.1f℃，日照 %d 小时", fc.size(), maxT, sun));
        }
        return b;
    }

    /**
     * 大田样本换算：区域气象 → 四类胁迫指标。
     * 土壤墒情用简化水量平衡（降水补给 - 辐射与温度驱动的蒸散）推算，因此标注为「推算值」而非传感器真值。
     */
    public FieldSeriesVO fieldSeries(MeteoSpot spot, int hours) {
        int h = hours <= 0 ? 48 : Math.min(hours, 72);
        List<WeatherPoint> pts = engine.history(spot, LocalDateTime.now(), h);
        List<FieldSeriesVO.Sample> samples = new ArrayList<>();
        List<FieldSeriesVO.Row> rows = new ArrayList<>();
        FieldSeriesVO.PercentileSummary sm = new FieldSeriesVO.PercentileSummary();
        sm.setTempMax(-999);
        sm.setTempMin(999);
        sm.setSoilMin(999);
        double soil = 62;
        double humSum = 0;
        double soilSum = 0;
        double lightMax = 0;
        for (WeatherPoint p : pts) {
            double radiation = p.getLight() / 118.0;
            double et = Math.max(0, 0.00035 * radiation + 0.006 * (p.getTemp() - 10));
            soil = clamp(soil - et * 3.2 + p.getPrecip() * 5.0, 12, 95);
            FieldSeriesVO.Row row = new FieldSeriesVO.Row();
            row.setTime(p.getTime());
            row.setTemp(p.getTemp());
            row.setHumidity(p.getHumidity());
            row.setSoilMoisture(round(soil, 1));
            row.setLight(p.getLight());
            row.setPrecip(p.getPrecip());
            row.setWindSpeed(p.getWindSpeed());
            rows.add(row);
            samples.add(new FieldSeriesVO.Sample(p.getTime(), "TEMP", p.getTemp()));
            samples.add(new FieldSeriesVO.Sample(p.getTime(), "HUMIDITY", p.getHumidity()));
            samples.add(new FieldSeriesVO.Sample(p.getTime(), "SOIL_MOISTURE", row.getSoilMoisture()));
            samples.add(new FieldSeriesVO.Sample(p.getTime(), "LIGHT", p.getLight()));
            sm.setTempMax(Math.max(sm.getTempMax(), p.getTemp()));
            sm.setTempMin(Math.min(sm.getTempMin(), p.getTemp()));
            sm.setSoilMin(Math.min(sm.getSoilMin(), soil));
            sm.setLightMax(Math.max(sm.getLightMax(), p.getLight()));
            sm.setPrecipSum(sm.getPrecipSum() + p.getPrecip());
            humSum += p.getHumidity();
            soilSum += soil;
        }
        sm.setTempMax(round(sm.getTempMax(), 1));
        sm.setTempMin(round(sm.getTempMin(), 1));
        sm.setSoilMin(round(sm.getSoilMin(), 1));
        sm.setSoilMean(round(soilSum / Math.max(1, pts.size()), 1));
        sm.setHumidityMean(round(humSum / Math.max(1, pts.size()), 1));
        sm.setPrecipSum(round(sm.getPrecipSum(), 1));

        FieldSeriesVO vo = new FieldSeriesVO();
        vo.setRegion(spot);
        vo.setHours(h);
        vo.setAnchor(pts.get(pts.size() - 1).getTime());
        vo.setSoilModel("简化水量平衡：墒情 = 上时段墒情 + 降水×5.0 − 蒸散（辐射与温度驱动）×3.2");
        vo.setNote("露天大田模拟：无本地传感器输入，四项指标全部由区域气象换算，结果仅作参考");
        vo.setSummary(sm);
        vo.setSamples(samples);
        vo.setRows(rows);
        return vo;
    }

    private double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }

    private double round(double v, int scale) {
        double f = Math.pow(10, scale);
        return Math.round(v * f) / f;
    }

    /** 当前时钟整点，供上层统一锚点 */
    public String now() {
        return LocalDateTime.now().format(FMT);
    }
}