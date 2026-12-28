package com.agri.market.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 加入购物车请求体
 */
@Data
public class CartAddRequest {

    private Long productId;

    private Integer quantity;

    /** 未登录演示时可直接指定买家 */
    private Long buyerId;
}
