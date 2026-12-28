package com.agri.market.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("t_order")
public class Order {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String orderNo;

    private Long productId;

    private String productName;

    private Long buyerId;

    private String buyerName;

    private Integer quantity;

    private BigDecimal amount;

    /** 0-待付款 1-已付款 2-已发货 3-已完成 */
    private Integer status;

    /** 幂等键，唯一索引，同一个键只会有一张订单 */
    private String requestNo;

    /** 是否为幂等重放（命中已有订单），不落库，仅返回给前端 */
    @TableField(exist = false)
    private Boolean replayed = false;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;
}
