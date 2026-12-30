package com.agri.stress.infrastructure.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class DeviceInfo {

    private Long id;
    private String deviceNo;
    private String name;
    private String type;
    private Long farmId;

    private Integer status;
    private LocalDateTime lastHeartbeat;
}
