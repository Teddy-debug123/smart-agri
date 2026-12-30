package com.agri.forecast.domain.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_forecast_plan")
public class ForecastPlan {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long taskId;
    private Long parcelId;

    private String planType;
    private String title;
    private String riskLevel;
    private String actionsJson;
    private String expectedEffect;

    private String status;
    private LocalDateTime appliedAt;
    private LocalDateTime createTime;
}
