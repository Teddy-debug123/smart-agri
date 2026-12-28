package com.agri.farm.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("t_farm")
public class Farm {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属农户 */
    private Long userId;

    /** 地块/大棚名称 */
    private String name;

    /** 面积（亩） */
    private BigDecimal area;

    private String address;

    /** 主要作物 */
    private String cropType;

    /** 1-大田 2-大棚 3-果园 */
    private Integer farmType;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;
}
