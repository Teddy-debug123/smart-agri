package com.agri.resource.domain.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 地块台账聚合根 LandParcel
 * <p>聚合内维护地块基础信息、土壤/气象元数据引用及数据版本；任何变更产生地块变更领域事件。</p>
 */
@Data
@TableName("t_land_parcel")
public class LandParcel {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String parcelNo;
    private Long farmId;
    private Long userId;
    private String name;
    private BigDecimal area;
    private String address;
    private String cropType;
    private Integer farmType;
    private String soilType;
    private String irrigationType;
    private Integer status;
    private BigDecimal longitude;
    private BigDecimal latitude;
    /** 数据版本（乐观锁） */
    private Integer version;
    /** 数据来源：BASELINE/MANUAL/IMPORT/API */
    private String source;
    private String traceId;
    private String createdBy;
    private String updatedBy;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    @TableLogic
    private Integer deleted;
}
