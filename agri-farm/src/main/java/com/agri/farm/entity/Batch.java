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

    /** 作物名称 */
    private String cropName;

    /** 品种 */
    private String variety;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate plantDate;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate harvestDate;

    /** 预计产量（kg） */
    private BigDecimal expectYield;

    /** 1-生长中 2-已收获 */
    private Integer status;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;
}
