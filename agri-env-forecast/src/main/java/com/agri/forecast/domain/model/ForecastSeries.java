package com.agri.forecast.domain.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 逐点推演序列（含置信区间与来源）
 */
@Data
@TableName("t_forecast_series")
public class ForecastSeries {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long taskId;
    private String metricCode;
    private LocalDateTime forecastTime;
    private BigDecimal value;
    private BigDecimal lowerBound;
    private BigDecimal upperBound;
    private String confidence;
    /** LOCAL_TREND / WEATHER_API / DIURNAL */
    private String source;
}
