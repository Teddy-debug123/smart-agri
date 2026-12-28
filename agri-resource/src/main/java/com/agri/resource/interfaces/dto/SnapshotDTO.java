package com.agri.resource.interfaces.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 资源快照视图（列表不返回大字段 payload）
 */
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
