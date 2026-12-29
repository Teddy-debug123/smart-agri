package com.agri.meteo.domain.model;

import lombok.Getter;

/**
 * 数据可信度三档：实况反演 / 商业预报 / 缓存兜底
 */
@Getter
public enum Confidence {

    AUTHORITATIVE("权威实况", "区域实况反演 · CMA-RT 适配位"),
    COMMERCIAL("商业预报", "数值预报 · ECMWF-IFS 适配位"),
    CACHE("缓存兜底", "气候态缓存 · CLIMATOLOGY 外推");

    private final String label;
    private final String source;

    Confidence(String label, String source) {
        this.label = label;
        this.source = source;
    }
}