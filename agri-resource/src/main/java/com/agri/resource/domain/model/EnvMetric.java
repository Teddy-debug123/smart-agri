package com.agri.resource.domain.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 环境指标时序实体（温度/湿度/土壤湿度/光照/CO2/土壤pH）
 */
@Data
@TableName("t_env_metric")
public class EnvMetric {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long parcelId;
    private Long farmId;
    private String deviceNo;
    private String metricCode;
    private String metricName;
    private BigDecimal value;
    private String unit;
    private LocalDateTime collectTime;
    private Integer quality;
    private Integer version;
    private String source;
    private String traceId;
    private String createdBy;
    private LocalDateTime createTime;
}
