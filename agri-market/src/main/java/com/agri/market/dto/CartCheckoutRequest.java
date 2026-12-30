package com.agri.market.dto;

import lombok.Data;

import java.util.List;

@Data
public class CartCheckoutRequest {

    private List<Long> itemIds;

    private String receiverName;

    private String receiverPhone;

    private String receiverAddress;
}
