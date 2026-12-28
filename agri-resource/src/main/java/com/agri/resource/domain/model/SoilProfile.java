package com.agri.resource.domain.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 土壤基础元数据实体（值对象集合：理化指标）
 */
@Data
@TableName("t_soil_metadata")
public class SoilProfile {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long parcelId;
    private String soilType;
    private BigDecimal ph;
    private BigDecimal organicMatter;
    private BigDecimal nitrogen;
    private BigDecimal phosphorus;
    private BigDecimal potassium;
    private BigDecimal moisture;
    private String samplingDepth;
    private LocalDateTime samplingTime;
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
