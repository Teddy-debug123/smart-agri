package com.agri.farm.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("t_batch")
public class Batch {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long farmId;

    private String cropName;

    private String variety;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate plantDate;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate harvestDate;

    private BigDecimal expectYield;

    private Integer status;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;
}
