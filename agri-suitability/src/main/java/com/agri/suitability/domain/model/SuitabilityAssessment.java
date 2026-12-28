package com.agri.suitability.domain.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 适宜性评估聚合根 Assessment
 */
@Data
@TableName("t_suitability_assessment")
public class SuitabilityAssessment {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String assessmentNo;
    private Long parcelId;
    private Long farmId;
    private String parcelName;
    private String currentCrop;
    private String primaryCrop;
    private BigDecimal totalScore;
    private String grade;
    private String riskLevel;
    private Integer riskCount;
    private String recommendedCrop;
    private String zoneType;
    private String dimensionScores;
    private String cropRanking;
    private String advice;
    private String resourceDataVersion;
    private Long snapshotId;
    private String triggerType;
    private String baselineJson;
    private String traceId;
    private String source;
    private String createdBy;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer version;
    @TableLogic
    private Integer deleted;
}
