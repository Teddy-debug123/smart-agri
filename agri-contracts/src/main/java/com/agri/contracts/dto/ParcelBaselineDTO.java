package com.agri.contracts.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.Map;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class ParcelBaselineDTO {

    private ParcelDTO parcel;
    private SoilProfileDTO soilProfile;
    private WeatherObservationDTO weatherLatest;

    private Map<String, MetricStatDTO> envStats;

    private String dataVersion;
    private Long snapshotId;
    private String snapshotNo;
    private LocalDateTime capturedAt;
}
