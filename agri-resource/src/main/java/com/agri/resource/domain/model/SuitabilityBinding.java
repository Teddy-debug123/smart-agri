package com.agri.resource.domain.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 适宜性评估结果关联绑定（与 agri-suitability 弱耦合关联）
 */
@Data
@TableName("t_suitability_binding")
public class SuitabilityBinding {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long parcelId;
    private Long assessmentId;
    private String assessmentNo;
    private String cropName;
    private BigDecimal totalScore;
    private String grade;
    private String riskLevel;
    private Integer riskCount;
    private String recommendedCrop;
    private String zoneType;
    private LocalDateTime evaluatedAt;
    private Integer assessmentVersion;
    private String source;
    private String traceId;
    private String createdBy;
    private String updatedBy;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
