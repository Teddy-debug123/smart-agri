package com.agri.suitability.domain.service;

import lombok.Data;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Data
public class ResourceIndicators {

    private BigDecimal temp;
    private BigDecimal humidity;
    private BigDecimal soilMoisture;
    private BigDecimal light;
    private BigDecimal ph;
    private BigDecimal co2;
    private BigDecimal organicMatter;

    private List<String> defaultedDimensions = new ArrayList<>();
}
