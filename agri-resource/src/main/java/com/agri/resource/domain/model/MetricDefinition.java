package com.agri.resource.domain.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 指标元数据定义（统一口径、有效范围校验）
 */
@Data
@TableName("t_metric_definition")
public class MetricDefinition {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String metricCode;
    private String metricName;
    private String unit;
    private String category;
    private BigDecimal validMin;
    private BigDecimal validMax;
    private BigDecimal optimalMin;
    private BigDecimal optimalMax;
    private String description;
    private Integer enabled;
    private Integer version;
    private String source;
    private String traceId;
    private String createdBy;
    private String updatedBy;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
