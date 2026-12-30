package com.agri.market.dto;

import lombok.Data;

import java.math.BigDecimal;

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

    private Boolean onSale;
}
