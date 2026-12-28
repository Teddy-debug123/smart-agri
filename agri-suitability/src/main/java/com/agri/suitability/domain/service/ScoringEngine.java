package com.agri.suitability.domain.service;

import com.agri.contracts.dto.DimensionScoreDTO;
import com.agri.contracts.dto.MetricStatDTO;
import com.agri.contracts.dto.ParcelBaselineDTO;
import com.agri.contracts.dto.RiskWarningDTO;
import com.agri.suitability.domain.model.CropSuitabilityProfile;
import com.agri.suitability.domain.model.Grade;
import com.agri.suitability.domain.model.RiskLevel;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 适宜性评分领域引擎（纯计算，无状态）：
 * 1) 解析资源指标（环境传感器优先，土壤/气象元数据兜底，默认值兜底）
 * 2) 对各作物做七维加权评分（最优区间满分，安全区间线性衰减，超安全区间 0 分）
 * 3) 输出维度得分与风险预警
 */
@Component
public class ScoringEngine {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal FORTY = new BigDecimal("40");
    private static final BigDecimal SIXTY = new BigDecimal("60");
    private static final BigDecimal ZERO = BigDecimal.ZERO;

    /**
     * 从资源基线解析评分指标
     */
    public ResourceIndicators buildIndicators(ParcelBaselineDTO baseline) {
        ResourceIndicators indicators = new ResourceIndicators();
        Map<String, MetricStatDTO> envStats = baseline.getEnvStats() == null
                ? Collections.emptyMap() : baseline.getEnvStats();
        boolean hasWeather = baseline.getWeatherLatest() != null;
        boolean hasSoil = baseline.getSoilProfile() != null;

        // 温湿度/土壤湿度/CO2/pH 采用最新值反映当前状态，光照采用历史峰值避免夜间为0稀释
        indicators.setTemp(resolve(envLatest(envStats, "TEMP"), hasWeather ? baseline.getWeatherLatest().getTemperature() : null,
                new BigDecimal("22"), "TEMP", indicators));
        indicators.setHumidity(resolve(envLatest(envStats, "HUMIDITY"), hasWeather ? baseline.getWeatherLatest().getHumidity() : null,
                new BigDecimal("60"), "HUMIDITY", indicators));
        indicators.setSoilMoisture(resolve(envLatest(envStats, "SOIL_MOISTURE"), hasSoil ? baseline.getSoilProfile().getMoisture() : null,
                new BigDecimal("45"), "SOIL_MOISTURE", indicators));
        indicators.setLight(resolve(envMax(envStats, "LIGHT"), hasWeather ? baseline.getWeatherLatest().getLightIntensity() : null,
                new BigDecimal("20000"), "LIGHT", indicators));
        indicators.setPh(resolve(envLatest(envStats, "SOIL_PH"), hasSoil ? baseline.getSoilProfile().getPh() : null,
                new BigDecimal("6.5"), "SOIL_PH", indicators));
        indicators.setCo2(resolve(envLatest(envStats, "CO2"), hasWeather ? baseline.getWeatherLatest().getCo2() : null,
                new BigDecimal("450"), "CO2", indicators));
        indicators.setOrganicMatter(resolve(null, hasSoil ? baseline.getSoilProfile().getOrganicMatter() : null,
                new BigDecimal("2.0"), "ORGANIC_MATTER", indicators));
        return indicators;
    }

    /**
     * 对单一作物评估
     */
    public CropEvaluation evaluate(CropSuitabilityProfile p, ResourceIndicators i) {
        List<DimensionScoreDTO> dimensions = new ArrayList<>();
        List<RiskWarningDTO> risks = new ArrayList<>();

        evaluateDimension(dimensions, risks, "TEMP", "温度", i.getTemp(), "℃",
                p.getTempOptMin(), p.getTempOptMax(), p.getTempAbsMin(), p.getTempAbsMax(), p.getWeightTemp());
        evaluateDimension(dimensions, risks, "HUMIDITY", "空气湿度", i.getHumidity(), "%",
                p.getHumidityOptMin(), p.getHumidityOptMax(), p.getHumidityAbsMin(), p.getHumidityAbsMax(), p.getWeightHumidity());
        evaluateDimension(dimensions, risks, "SOIL_MOISTURE", "土壤湿度", i.getSoilMoisture(), "%",
                p.getSoilMoistureOptMin(), p.getSoilMoistureOptMax(), p.getSoilMoistureAbsMin(), p.getSoilMoistureAbsMax(), p.getWeightSoilMoisture());
        evaluateDimension(dimensions, risks, "LIGHT", "光照", i.getLight(), "lux",
                p.getLightOptMin(), p.getLightOptMax(), p.getLightAbsMin(), p.getLightAbsMax(), p.getWeightLight());
        evaluateDimension(dimensions, risks, "SOIL_PH", "土壤pH", i.getPh(), "",
                p.getPhOptMin(), p.getPhOptMax(), p.getPhAbsMin(), p.getPhAbsMax(), p.getWeightPh());
        evaluateDimension(dimensions, risks, "CO2", "CO2", i.getCo2(), "ppm",
                p.getCo2OptMin(), p.getCo2OptMax(), p.getCo2AbsMin(), p.getCo2AbsMax(), p.getWeightCo2());
        evaluateDimension(dimensions, risks, "ORGANIC_MATTER", "有机质", i.getOrganicMatter(), "%",
                p.getOmOptMin(), p.getOmOptMax(), p.getOmAbsMin(), p.getOmAbsMax(), p.getWeightOm());

        if (i.getDefaultedDimensions() != null && i.getDefaultedDimensions().size() >= 3) {
            RiskWarningDTO dataRisk = new RiskWarningDTO();
            dataRisk.setRiskCode("DATA_INSUFFICIENT");
            dataRisk.setRiskType("DATA");
            dataRisk.setLevel(RiskLevel.LOW.name());
            dataRisk.setMetricCode("DATA");
            dataRisk.setMetricName("数据完备性");
            dataRisk.setThresholdDesc("至少3项指标使用默认值");
            dataRisk.setMessage("部分资源指标缺失（" + String.join(",", i.getDefaultedDimensions()) + "），评估结果仅供参考");
            dataRisk.setSuggestion("建议补充环境传感器或土壤/气象元数据采集，提升评估精度");
            risks.add(dataRisk);
        }

        BigDecimal total = ZERO;
        for (DimensionScoreDTO d : dimensions) {
            total = total.add(d.getWeightedScore() == null ? ZERO : d.getWeightedScore());
        }
        total = total.setScale(2, RoundingMode.HALF_UP);
        Grade grade = Grade.fromScore(total);

        RiskLevel overall = RiskLevel.LOW;
        for (RiskWarningDTO risk : risks) {
            overall = RiskLevel.max(overall, RiskLevel.of(risk.getLevel()));
        }
        if (risks.isEmpty()) {
            overall = RiskLevel.LOW;
        }

        CropEvaluation evaluation = new CropEvaluation();
        evaluation.setProfile(p);
        evaluation.setTotalScore(total);
        evaluation.setGrade(grade.name());
        evaluation.setDimensions(dimensions);
        evaluation.setRisks(risks);
        evaluation.setRiskLevel(overall.name());
        return evaluation;
    }

    private void evaluateDimension(List<DimensionScoreDTO> dimensions, List<RiskWarningDTO> risks,
                                   String code, String label, BigDecimal value, String unit,
                                   BigDecimal optMin, BigDecimal optMax, BigDecimal absMin, BigDecimal absMax,
                                   BigDecimal weight) {
        DimensionScoreDTO dim = new DimensionScoreDTO();
        dim.setDimension(code);
        dim.setLabel(label);
        dim.setIndicatorValue(value);
        dim.setUnit(unit);
        dim.setWeight(weight);
        if (value == null || optMin == null || optMax == null || absMin == null || absMax == null) {
            dim.setScore(ZERO);
            dim.setWeightedScore(ZERO.setScale(2, RoundingMode.HALF_UP));
            dim.setStatus("NO_DATA");
            dim.setSuggestion("数据不足，无法评分");
            dimensions.add(dim);
            risks.add(risk(code, label, code, value, unit, optMin, optMax, absMin, absMax, RiskLevel.LOW, "数据缺失"));
            return;
        }
        BigDecimal score;
        String status;
        boolean lower;
        if (value.compareTo(optMin) >= 0 && value.compareTo(optMax) <= 0) {
            score = HUNDRED;
            status = "OPTIMAL";
            lower = false;
        } else if (value.compareTo(absMin) >= 0 && value.compareTo(absMax) <= 0) {
            lower = value.compareTo(optMin) < 0;
            if (lower) {
                BigDecimal span = optMin.subtract(absMin);
                BigDecimal ratio = span.signum() == 0 ? BigDecimal.ONE
                        : value.subtract(absMin).divide(span, 4, RoundingMode.HALF_UP);
                score = FORTY.add(SIXTY.multiply(ratio));
            } else {
                BigDecimal span = absMax.subtract(optMax);
                BigDecimal ratio = span.signum() == 0 ? BigDecimal.ONE
                        : absMax.subtract(value).divide(span, 4, RoundingMode.HALF_UP);
                score = FORTY.add(SIXTY.multiply(ratio));
            }
            score = clamp(score).setScale(2, RoundingMode.HALF_UP);
            status = "SUBOPTIMAL";
        } else {
            lower = value.compareTo(optMin) < 0;
            score = ZERO;
            status = "OUT_OF_RANGE";
        }
        BigDecimal weighted = score.multiply(weight == null ? ZERO : weight).setScale(2, RoundingMode.HALF_UP);
        dim.setScore(score);
        dim.setWeightedScore(weighted);
        dim.setStatus(status);
        String suggestion = suggestion(code, lower, status);
        dim.setSuggestion(status.equals("OPTIMAL") ? "指标处于最优区间" : suggestion);
        dimensions.add(dim);

        if (!"OPTIMAL".equals(status)) {
            RiskLevel level = "OUT_OF_RANGE".equals(status) ? RiskLevel.HIGH : RiskLevel.MEDIUM;
            risks.add(risk(code, label, code, value, unit, optMin, optMax, absMin, absMax, level,
                    "OUT_OF_RANGE".equals(status) ? "超出安全范围" : (lower ? "低于适宜下限" : "高于适宜上限")));
            RiskWarningDTO added = risks.get(risks.size() - 1);
            added.setSuggestion(suggestion);
        }
    }

    private RiskWarningDTO risk(String dimension, String label, String metricCode, BigDecimal value, String unit,
                                BigDecimal optMin, BigDecimal optMax, BigDecimal absMin, BigDecimal absMax,
                                RiskLevel level, String reason) {
        boolean lower = value != null && optMin != null && value.compareTo(optMin) < 0;
        RiskWarningDTO risk = new RiskWarningDTO();
        risk.setRiskCode(dimension + (lower ? "_LOW" : "_HIGH"));
        risk.setRiskType(mapRiskType(dimension));
        risk.setLevel(level.name());
        risk.setMetricCode(metricCode);
        risk.setMetricName(label);
        risk.setCurrentValue(value);
        if (optMin != null && optMax != null && absMin != null && absMax != null) {
            String u = unit == null ? "" : unit;
            risk.setThresholdDesc("适宜 " + optMin.stripTrailingZeros().toPlainString() + "~"
                    + optMax.stripTrailingZeros().toPlainString() + u + "，安全 "
                    + absMin.stripTrailingZeros().toPlainString() + "~" + absMax.stripTrailingZeros().toPlainString() + u);
        } else {
            risk.setThresholdDesc("阈值缺失");
        }
        String current = value == null ? "-" : value.stripTrailingZeros().toPlainString() + (unit == null ? "" : unit);
        risk.setMessage(label + "当前值 " + current + "，" + reason);
        risk.setSuggestion(suggestion(dimension, lower, "OUT_OF_RANGE".equals(level.name()) ? "OUT_OF_RANGE" : "SUBOPTIMAL"));
        return risk;
    }

    private String mapRiskType(String dimension) {
        switch (dimension) {
            case "TEMP":
                return "TEMPERATURE";
            case "ORGANIC_MATTER":
                return "NUTRIENT";
            case "DATA":
                return "DATA";
            default:
                return dimension;
        }
    }

    private String suggestion(String dimension, boolean lower, String status) {
        switch (dimension) {
            case "TEMP":
                return lower ? "温度偏低，建议加温保温并减少夜间通风" : "温度偏高，建议加强通风、遮阳降温";
            case "HUMIDITY":
                return lower ? "空气干燥，建议喷雾增湿或湿帘降温" : "湿度过高易诱发病害，建议通风排湿";
            case "SOIL_MOISTURE":
                return lower ? "土壤偏干，建议启动滴灌/水肥一体化补水" : "土壤过湿，建议排水松土并减少灌溉";
            case "LIGHT":
                return lower ? "光照不足，建议补光或清洁棚膜" : "光照过强，建议覆盖遮阳网防灼伤";
            case "SOIL_PH":
                return lower ? "土壤偏酸，建议施用石灰质或碱性调理剂" : "土壤偏碱，建议增施有机肥或酸性调理剂";
            case "CO2":
                return lower ? "CO2不足，建议合理通风或补充气肥" : "CO2偏高，建议加强通风换气";
            case "ORGANIC_MATTER":
                return lower ? "有机质偏低，建议增施有机肥或秸秆还田" : "有机质偏高，注意控制有机肥用量";
            default:
                return "数据不足，建议补全采集数据";
        }
    }

    private BigDecimal clamp(BigDecimal score) {
        if (score.compareTo(ZERO) < 0) {
            return ZERO;
        }
        return score.compareTo(HUNDRED) > 0 ? HUNDRED : score;
    }

    private BigDecimal resolve(BigDecimal primary, BigDecimal secondary, BigDecimal def,
                               String dimension, ResourceIndicators indicators) {
        if (primary != null) {
            return primary;
        }
        if (secondary != null) {
            return secondary;
        }
        indicators.getDefaultedDimensions().add(dimension);
        return def;
    }

    private BigDecimal envLatest(Map<String, MetricStatDTO> stats, String code) {
        MetricStatDTO stat = stats.get(code);
        if (stat == null) {
            return null;
        }
        return stat.getLatestValue() != null ? stat.getLatestValue() : stat.getAvgValue();
    }

    private BigDecimal envMax(Map<String, MetricStatDTO> stats, String code) {
        MetricStatDTO stat = stats.get(code);
        if (stat == null) {
            return null;
        }
        return stat.getMaxValue() != null ? stat.getMaxValue() : stat.getAvgValue();
    }
}
