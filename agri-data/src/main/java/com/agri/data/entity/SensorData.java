package com.agri.data.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("t_sensor_data")
public class SensorData {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String deviceNo;

    private Long farmId;

    /** 温度 / 湿度 / 土壤湿度 / 光照 / CO2 / 土壤pH */
    private String metric;

    private BigDecimal value;

    private String unit;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime collectTime;
}
