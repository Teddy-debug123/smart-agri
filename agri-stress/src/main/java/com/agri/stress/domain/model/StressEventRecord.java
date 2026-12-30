package com.agri.stress.domain.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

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
