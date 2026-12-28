package com.agri.stress.infrastructure.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * agri-device 设备信息（只读）：用于执行器状态与根因溯源
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class DeviceInfo {

    private Long id;
    private String deviceNo;
    private String name;
    private String type;
    private Long farmId;
    /** 0-离线 1-在线 */
    private Integer status;
    private LocalDateTime lastHeartbeat;
}
