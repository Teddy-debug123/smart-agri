package com.agri.meteo.application;

import com.agri.contracts.common.ErrorCode;
import com.agri.contracts.exception.ApiException;
import com.agri.meteo.domain.model.MeteoSpot;
import com.agri.meteo.domain.model.WeatherPoint;
import com.agri.meteo.domain.service.RegionCatalog;
import com.agri.meteo.domain.service.SyntheticWeatherEngine;
import com.agri.meteo.interfaces.dto.BoundaryAdjustRequest;
import com.agri.meteo.interfaces.dto.BoundaryAdjustVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 推演边界服务：把区域气象当作「边界参考」，修正室内推演给出的预胁迫概率，并生成三套预案的气象联动备注。
 *
 * <p>修正只作用在概率上，不改变推演曲线与预案动作本身，保证 env-forecast 的原有业务逻辑不被破坏；
 * 每个窗口都会带上修正因子与气象依据，便于在页面上标注「概率已结合区域气象修正」。</p>
 */
@Slf4j
@Service
public class BoundaryAdjustService {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final String[] PLAN_TYPES = {"CONSERVATIVE", "ENERGY_SAVING", "CROP_FIRST"};
    private static final String[] PLAN_LABELS = {"保守", "节能", "优先保作物"};

    private final RegionCatalog catalog;
    private final SyntheticWeatherEngine engine;

    public BoundaryAdjustService(RegionCatalog catalog, SyntheticWeatherEngine engine) {
        this.catalog = catalog;
        this.engine = engine;
    }

    public BoundaryAdjustVO adjust(BoundaryAdjustRequest req) {
        MeteoSpot spot = catalog.resolve(req.getRegionCode(), req.getDistrict(), req.getLat(), req.getLon());
        if (spot == null) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "无法解析气象区域：请提供有效的经纬度或区域编码");
        }
        LocalDateTime anchor = LocalDateTime.now();
        List<WeatherPoint> series = engine.forecast(spot, anchor, 72);

        BoundaryAdjustVO vo = new BoundaryAdjustVO();
        vo.setRegion(spot);
        vo.setWeatherAdjusted(true);
        vo.setDegrade(false);
        vo.setNote("概率已结合区域气象修正；区域气象仅作边界参考，不替代室内传感真值");

        List<BoundaryAdjustRequest.Window> reqWindows =
                req.getWindows() == null ? new ArrayList<>() : req.getWindows();
        // 无窗口时用未来 24h 全段生成一条参考
        BoundaryAdjustRequest.Window fallback = new BoundaryAdjustRequest.Window();
        fallback.setStressType("BOUNDARY");
        fallback.setStressLevel("NONE");
        fallback.setStart(anchor.format(FMT));
        fallback.setEnd(anchor.plusHours(24).format(FMT));
        fallback.setProbability(0.5);
        List<BoundaryAdjustRequest.Window> windows = reqWindows.isEmpty()
                ? java.util.Collections.singletonList(fallback) : reqWindows;

        List<BoundaryAdjustVO.Window> out = new ArrayList<>();
        Stat overall = null;
        for (BoundaryAdjustRequest.Window w : windows) {
            Stat stat = statOf(series, w.getStart(), w.getEnd());
            overall = overall == null ? stat : overall.merge(stat);
            out.add(adjustWindow(w, stat, series));
        }
        vo.setWindows(out);
        vo.setSummary(summary(overall, series));
        // 预案备注统一参考「未来 24h」的区域气象，避免只盯某个短窗口导致漏掉降雨/阴雨过程
        Stat next24 = statOf(series, anchor.format(FMT), anchor.plusHours(24).format(FMT));
        vo.setPlanNotes(planNotes(next24, spot));
        log.info("区域气象边界修正完成 region={}, windows={}", spot.displayName(), out.size());
        return vo;
    }

    /** 单窗口修正：按胁迫类型选择气象敏感项，输出修正因子与中文依据 */
    private BoundaryAdjustVO.Window adjustWindow(BoundaryAdjustRequest.Window w, Stat s, List<WeatherPoint> series) {
        double base = w.getProbability() == null ? 0.35 : clamp(w.getProbability(), 0, 1);
        double cloudNorm = clamp(s.meanCloud / 100.0, 0, 1);
        double rainNorm = clamp(s.sumPrecip / 6.0, 0, 1);
        double humidNorm = clamp((s.meanHumidity - 60) / 35.0, 0, 1);
        double windNorm = clamp(s.maxWind / 12.0, 0, 1);
        double heatNorm = clamp((s.maxTemp - 28) / 12.0, 0, 1.2);

        double factor = 1.0;
        String reason;
        String type = w.getStressType() == null ? "" : w.getStressType().toUpperCase();
        switch (type) {
            case "DROUGHT":
                factor = 1.12 - 0.55 * rainNorm;
                reason = s.sumPrecip > 0.5
                        ? String.format("窗口内预报降雨 %.1fmm，土壤水分补给充足，干旱风险下调", s.sumPrecip)
                        : String.format("窗口内几乎无有效降水、最高温 %.1f℃，蒸散偏强，干旱风险上调", s.maxTemp);
                break;
            case "HEAT":
                factor = 0.78 + 0.85 * heatNorm - 0.18 * cloudNorm;
                reason = String.format("室外最高温 %.1f℃、平均云量 %.0f%%，按热负荷重算体感累积", s.maxTemp, s.meanCloud);
                break;
            case "HIGH_LIGHT":
                factor = 1.05 - 0.5 * cloudNorm;
                reason = String.format("室外平均云量 %.0f%%，按云遮挡折减到达冠层的强光累积", s.meanCloud);
                break;
            case "LOW_LIGHT":
                factor = 0.76 + 0.5 * cloudNorm + 0.25 * rainNorm;
                reason = String.format("室外平均云量 %.0f%%、日照 %d 小时，弱光累积按天气订正", s.meanCloud, s.sunshineHours);
                break;
            case "HUMID_STUFFY":
                factor = 0.82 + 0.45 * humidNorm + 0.32 * rainNorm - 0.18 * windNorm;
                reason = String.format("室外湿度均值 %.0f%%、风速峰值 %.1fm/s，通风能力按边界订正", s.meanHumidity, s.maxWind);
                break;
            default:
                factor = 1.0;
                reason = "该窗口无对应气象敏感项，概率保持不变";
        }
        factor = clamp(factor, 0.25, 2.2);
        BoundaryAdjustVO.Window vo = new BoundaryAdjustVO.Window();
        vo.setStressType(w.getStressType());
        vo.setStressLevel(w.getStressLevel());
        vo.setStart(w.getStart());
        vo.setEnd(w.getEnd());
        vo.setBaseProbability(round(base, 3));
        vo.setProbability(round(clamp(base * factor, 0.02, 0.98), 3));
        vo.setAdjustFactor(round(factor, 3));
        vo.setReason(reason);
        return vo;
    }

    /** 三套预案的气象联动备注：只追加说明，不改动预案动作 */
    private List<BoundaryAdjustVO.PlanNote> planNotes(Stat s, MeteoSpot spot) {
        boolean rain = s.sumPrecip >= 0.5;
        boolean cloudy = s.meanCloud >= 60;
        boolean hot = s.maxTemp >= 33;
        boolean windy = s.maxWind >= 9.0;
        List<BoundaryAdjustVO.PlanNote> list = new ArrayList<>();
        for (int i = 0; i < PLAN_TYPES.length; i++) {
            String note;
            String trigger;
            if (i == 0) {
                if (rain) {
                    note = String.format("参考未来降雨预报（%.1fmm），自动取消灌溉任务，改为雨前通风除湿", s.sumPrecip);
                    trigger = "RAIN";
                } else if (hot) {
                    note = String.format("参考未来最高温 %.1f℃ 预报，遮阳与湿帘启动时刻前移 30 分钟", s.maxTemp);
                    trigger = "HEAT";
                } else {
                    note = String.format("未来 24h 最高温 %.1f℃、累计降水 %.1fmm，未触发取消灌溉条件，保守阈值照常执行",
                            s.maxTemp, s.sumPrecip);
                    trigger = "NORMAL";
                }
            } else if (i == 1) {
                if (cloudy) {
                    note = String.format("室外持续阴雨（平均云量 %.0f%%），调高补光权重，压缩通风能耗", s.meanCloud);
                    trigger = "CLOUDY";
                } else if (hot) {
                    note = "室外高温，节能方案改为夜间通风蓄冷，白天少开设备";
                    trigger = "HEAT";
                } else {
                    note = String.format("未来 24h 平均云量 %.0f%%、日照 %d 小时，节能方案优先自然通风与自然采光",
                            s.meanCloud, s.sunshineHours);
                    trigger = "NORMAL";
                }
            } else {
                if (rain) {
                    note = "降雨窗口与追肥作业冲突，先完成雨前追肥与棚膜加固，再恢复常规调控";
                    trigger = "RAIN";
                } else if (windy) {
                    note = String.format("预报阵风 %.1fm/s，卷帘与喷灌作业顺延至风力回落", s.maxWind);
                    trigger = "WIND";
                } else {
                    note = String.format("未来 24h 阵风 %.1fm/s、湿度均值 %.0f%%，优先保作物方案按原计划下发",
                            s.maxWind, s.meanHumidity);
                    trigger = "NORMAL";
                }
            }
            BoundaryAdjustVO.PlanNote pn = new BoundaryAdjustVO.PlanNote();
            pn.setPlanType(PLAN_TYPES[i]);
            pn.setPlanTypeLabel(PLAN_LABELS[i]);
            pn.setNote(note);
            pn.setTrigger(trigger);
            list.add(pn);
        }
        return list;
    }

    private BoundaryAdjustVO.Summary summary(Stat s, List<WeatherPoint> series) {
        WeatherPoint last = series.get(series.size() - 1);
        BoundaryAdjustVO.Summary sm = new BoundaryAdjustVO.Summary();
        sm.setMaxTemp(round(s.maxTemp, 1));
        sm.setMinTemp(round(s.minTemp, 1));
        sm.setMeanCloud(round(s.meanCloud, 1));
        sm.setSumPrecip(round(s.sumPrecip, 1));
        sm.setMaxWind(round(s.maxWind, 1));
        sm.setMeanHumidity(round(s.meanHumidity, 1));
        sm.setRainHours(s.rainHours);
        sm.setConfidence(last.getConfidence());
        sm.setConfidenceLabel(last.getConfidenceLabel());
        return sm;
    }

    /** 窗口内统计：时间解析失败时退化为未来 24h 全段 */
    private Stat statOf(List<WeatherPoint> series, String start, String end) {
        LocalDateTime from = parse(start);
        LocalDateTime to = parse(end);
        if (from == null || to == null || !to.isAfter(from)) {
            LocalDateTime anchor = LocalDateTime.parse(series.get(0).getTime().replace(' ', 'T'));
            from = anchor;
            to = anchor.plusHours(24);
        }
        Stat s = new Stat();
        s.maxTemp = -999;
        s.minTemp = 999;
        boolean any = false;
        for (WeatherPoint p : series) {
            LocalDateTime t = parse(p.getTime());
            if (t == null || t.isBefore(from) || t.isAfter(to)) {
                continue;
            }
            any = true;
            s.maxTemp = Math.max(s.maxTemp, p.getTemp());
            s.minTemp = Math.min(s.minTemp, p.getTemp());
            s.meanCloud += p.getCloud();
            s.sumPrecip += p.getPrecip();
            s.maxWind = Math.max(s.maxWind, p.getWindSpeed());
            s.meanHumidity += p.getHumidity();
            if (p.getPrecip() >= 0.1) {
                s.rainHours++;
            }
            if (p.isSunshine()) {
                s.sunshineHours++;
            }
            s.count++;
        }
        if (!any) {
            return statOf(series, null, null);
        }
        s.meanCloud /= Math.max(1, s.count);
        s.meanHumidity /= Math.max(1, s.count);
        return s;
    }

    private LocalDateTime parse(String text) {
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        try {
            return LocalDateTime.parse(text.trim().replace(' ', 'T'));
        } catch (Exception e) {
            return null;
        }
    }

    private double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }

    private double round(double v, int scale) {
        double f = Math.pow(10, scale);
        return Math.round(v * f) / f;
    }

    private static class Stat {
        double maxTemp;
        double minTemp;
        double meanCloud;
        double sumPrecip;
        double maxWind;
        double meanHumidity;
        int rainHours;
        int sunshineHours;
        int count;

        Stat merge(Stat o) {
            Stat s = new Stat();
            s.maxTemp = Math.max(maxTemp, o.maxTemp);
            s.minTemp = Math.min(minTemp, o.minTemp);
            s.meanCloud = (meanCloud + o.meanCloud) / 2;
            s.sumPrecip = sumPrecip + o.sumPrecip;
            s.maxWind = Math.max(maxWind, o.maxWind);
            s.meanHumidity = (meanHumidity + o.meanHumidity) / 2;
            s.rainHours = rainHours + o.rainHours;
            s.sunshineHours = sunshineHours + o.sunshineHours;
            s.count = count + o.count;
            return s;
        }
    }
}