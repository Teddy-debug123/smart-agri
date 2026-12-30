package com.agri.resource.domain.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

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

    private Integer version;

    private String source;
    private String traceId;
    private String createdBy;
    private String updatedBy;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    @TableLogic
    private Integer deleted;
}
