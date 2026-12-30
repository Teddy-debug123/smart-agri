package com.agri.market.dto;

import lombok.Data;

import java.util.List;

@Data
public class OrderPayRequest {

    private List<Long> orderIds;

    private String payMethod;
}
