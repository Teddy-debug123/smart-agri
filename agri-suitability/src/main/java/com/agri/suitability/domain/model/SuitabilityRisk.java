package com.agri.suitability.domain.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 适宜性风险预警实体（评估聚合内实体）
 */
@Data
@TableName("t_suitability_risk")
public class SuitabilityRisk {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long assessmentId;
    private Long parcelId;
    private String cropName;
    private String riskCode;
    private String riskType;
    private String level;
    private String metricCode;
    private String metricName;
    private BigDecimal currentValue;
    private String thresholdDesc;
    private String message;
    private String suggestion;
    private LocalDateTime createTime;
}
