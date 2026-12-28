package com.agri.market.dto;

import lombok.Data;

import java.util.List;

/**
 * 购物车结算请求体：不传 itemIds 表示整车结算
 */
@Data
public class CartCheckoutRequest {

    private List<Long> itemIds;
}
