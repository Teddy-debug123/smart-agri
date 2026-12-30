package com.agri.resource.interfaces.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class SnapshotDTO {

    private Long id;
    private String snapshotNo;
    private Long parcelId;
    private Integer version;
    private String dataVersion;
    private String checksum;
    private String source;
    private String traceId;
    private String createdBy;
    private LocalDateTime createTime;
}
