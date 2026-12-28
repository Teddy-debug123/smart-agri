package com.agri.stress.application;

import com.agri.stress.domain.service.DeviceSnapshot;
import lombok.Data;

/**
 * 地块诊断上下文：作物、生育期、温室属性、执行器状态
 */
@Data
public class ParcelContext {

    private Long parcelId;
    private String cropName;
    private String growthStage;
    private boolean greenhouse;
    private Long ownerUserId;
    private DeviceSnapshot devices = new DeviceSnapshot();
}
