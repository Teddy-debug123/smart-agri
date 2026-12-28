package com.agri.stress.domain.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 单类胁迫事件明细：累积时长、峰值、阈值、越界比例、时间区间
 */
@Data
@TableName("t_stress_event")
public class StressEventRecord {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long diagnosisId;
    private String stressType;
    private String stressLevel;
    private Integer accumulatedMinutes;
    private BigDecimal peakValue;
    private BigDecimal thresholdValue;
    private BigDecimal exceedRatio;
    private String rootCause;
    private LocalDateTime startedAt;
    private LocalDateTime endedAt;
}
