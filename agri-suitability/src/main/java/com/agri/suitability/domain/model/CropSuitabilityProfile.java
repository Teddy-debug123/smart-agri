package com.agri.suitability.domain.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 作物适宜性参数配置（领域知识库：各指标最优区间/安全区间与权重）
 */
@Data
@TableName("t_crop_suitability_profile")
public class CropSuitabilityProfile {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String cropCode;
    private String cropName;
    private String category;

    private BigDecimal tempOptMin;
    private BigDecimal tempOptMax;
    private BigDecimal tempAbsMin;
    private BigDecimal tempAbsMax;

    private BigDecimal humidityOptMin;
    private BigDecimal humidityOptMax;
    private BigDecimal humidityAbsMin;
    private BigDecimal humidityAbsMax;

    private BigDecimal soilMoistureOptMin;
    private BigDecimal soilMoistureOptMax;
    private BigDecimal soilMoistureAbsMin;
    private BigDecimal soilMoistureAbsMax;

    private BigDecimal lightOptMin;
    private BigDecimal lightOptMax;
    private BigDecimal lightAbsMin;
    private BigDecimal lightAbsMax;

    private BigDecimal phOptMin;
    private BigDecimal phOptMax;
    private BigDecimal phAbsMin;
    private BigDecimal phAbsMax;

    private BigDecimal co2OptMin;
    private BigDecimal co2OptMax;
    private BigDecimal co2AbsMin;
    private BigDecimal co2AbsMax;

    private BigDecimal omOptMin;
    private BigDecimal omOptMax;
    private BigDecimal omAbsMin;
    private BigDecimal omAbsMax;

    private BigDecimal weightTemp;
    private BigDecimal weightHumidity;
    private BigDecimal weightSoilMoisture;
    private BigDecimal weightLight;
    private BigDecimal weightPh;
    private BigDecimal weightCo2;
    private BigDecimal weightOm;

    private String description;
    private Integer enabled;
    private Integer version;
    private String createdBy;
    private String updatedBy;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
