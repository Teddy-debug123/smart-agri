package com.agri.suitability.domain.service;

import lombok.Data;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 资源指标值对象：由资源基线解析出的评分输入（环境传感器优先，土壤/气象元数据兜底）
 */
@Data
public class ResourceIndicators {

    private BigDecimal temp;
    private BigDecimal humidity;
    private BigDecimal soilMoisture;
    private BigDecimal light;
    private BigDecimal ph;
    private BigDecimal co2;
    private BigDecimal organicMatter;
    /** 使用了默认兜底值的维度 */
    private List<String> defaultedDimensions = new ArrayList<>();
}
