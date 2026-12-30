package com.agri.stress.application;

import com.agri.stress.domain.service.DeviceSnapshot;
import lombok.Data;

@Data
public class ParcelContext {

    private Long parcelId;
    private String cropName;
    private String growthStage;
    private boolean greenhouse;
    private Long ownerUserId;
    private DeviceSnapshot devices = new DeviceSnapshot();
}
