package com.agri.contracts.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 地块资源基线聚合 DTO：agri-suitability 拉取的基础数据契约
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class ParcelBaselineDTO {

    private ParcelDTO parcel;
    private SoilProfileDTO soilProfile;
    private WeatherObservationDTO weatherLatest;
    /** key 为 metricCode：TEMP/HUMIDITY/SOIL_MOISTURE/LIGHT/CO2/SOIL_PH */
    private Map<String, MetricStatDTO> envStats;
    /** 基线数据版本（内容摘要），用于评估幂等与重算判定 */
    private String dataVersion;
    private Long snapshotId;
    private String snapshotNo;
    private LocalDateTime capturedAt;
}
