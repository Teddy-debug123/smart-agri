package com.agri.resource.domain.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 资源基线数据快照实体（数据快照表）
 */
@Data
@TableName("t_resource_snapshot")
public class ResourceSnapshot {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String snapshotNo;
    private Long parcelId;
    private Integer version;
    private String payload;
    private String dataVersion;
    private String checksum;
    private String source;
    private String traceId;
    private String createdBy;
    private LocalDateTime createTime;
}
