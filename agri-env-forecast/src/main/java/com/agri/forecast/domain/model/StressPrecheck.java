package com.agri.forecast.domain.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("t_stress_precheck")
public class StressPrecheck {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long taskId;
    private String stressType;
    private String stressLevel;
    private BigDecimal probability;
    private LocalDateTime windowStart;
    private LocalDateTime windowEnd;
    private String rootCause;
}
