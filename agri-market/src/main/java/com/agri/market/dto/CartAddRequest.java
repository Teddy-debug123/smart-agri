package com.agri.market.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class CartAddRequest {

    private Long productId;

    private Integer quantity;

    private Long buyerId;
}
