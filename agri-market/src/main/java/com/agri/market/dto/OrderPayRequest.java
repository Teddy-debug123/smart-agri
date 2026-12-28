package com.agri.market.dto;

import lombok.Data;

import java.util.List;

/**
 * 订单付款请求体：一次付一批待付款订单
 */
@Data
public class OrderPayRequest {

    private List<Long> orderIds;
}
