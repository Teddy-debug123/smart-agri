package com.agri.stress.domain.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 胁迫诊断记录（写模型）：一次实时/回溯/预演诊断的完整结论
 */
@Data
@TableName("t_stress_diagnosis")
public class StressDiagnosis {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String diagnosisNo;
    private Long parcelId;
    private String cropName;
    private String growthStage;
    /** REALTIME / RETRO / PREDICT */
    private String mode;
    private LocalDateTime windowStart;
    private LocalDateTime windowEnd;
    private String stressLevel;
    private String dominantType;
    private Integer accumulatedMinutes;
    private BigDecimal accumulateIndex;
    private Integer instantExceeded;
    /** NATURAL_WEATHER / DEVICE_INACTIVE / MIXED / UNKNOWN */
    private String rootCause;
    /** OK / DRIFT_FILTERED */
    private String dataQuality;
    private String summary;
    private String evidenceJson;
    private String metricIds;
    private LocalDateTime createdAt;
}
