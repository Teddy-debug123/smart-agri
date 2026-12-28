package com.agri.alert.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("t_alert_rule")
public class AlertRule {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long farmId;

    /** 温度 / 湿度 / 土壤湿度 / 光照 / CO2 */
    private String metric;

    private BigDecimal minValue;

    private BigDecimal maxValue;

    /** 1-提示 2-警告 3-严重 */
    private Integer level;

    /** 1-启用 0-停用 */
    private Integer enabled;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;
}
