package com.agri.market.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 购物车行视图：把商品价格/库存一起带出来，前端不用再查一次商品
 */
@Data
public class CartItemView {

    private Long id;

    private Long productId;

    private String productName;

    private String unit;

    private BigDecimal price;

    private Integer quantity;

    private Integer stock;

    private BigDecimal amount;

    /** 商品是否还在架上 */
    private Boolean onSale;
}
