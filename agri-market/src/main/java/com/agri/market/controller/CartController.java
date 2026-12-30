package com.agri.market.controller;

import com.agri.common.result.R;
import com.agri.market.dto.CartAddRequest;
import com.agri.market.dto.CartCheckoutRequest;
import com.agri.market.dto.CartItemView;
import com.agri.market.service.MarketService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/cart")
public class CartController {

    @Autowired
    private MarketService marketService;

    @PostMapping("/items")
    public R<CartItemView> add(@RequestBody CartAddRequest req) {
        return R.ok(marketService.addToCart(req.getBuyerId(), req.getProductId(), req.getQuantity()));
    }

    @GetMapping
    public R<Map<String, Object>> list(@RequestParam(value = "buyerId", required = false) Long buyerId) {
        return R.ok(marketService.listCart(buyerId));
    }

    @PutMapping("/items/{id}")
    public R<Map<String, Object>> update(@PathVariable("id") Long id,
                                         @RequestParam("quantity") Integer quantity,
                                         @RequestParam(value = "buyerId", required = false) Long buyerId) {
        return R.ok(marketService.updateCartQuantity(buyerId, id, quantity));
    }

    @DeleteMapping("/items/{id}")
    public R<Map<String, Object>> remove(@PathVariable("id") Long id,
                                         @RequestParam(value = "buyerId", required = false) Long buyerId) {
        return R.ok(marketService.removeCartItem(buyerId, id));
    }

    @DeleteMapping
    public R<Map<String, Object>> clear(@RequestParam(value = "buyerId", required = false) Long buyerId) {
        return R.ok(marketService.clearCart(buyerId));
    }

    @PostMapping("/checkout")
    public R<Map<String, Object>> checkout(@RequestParam(value = "buyerId", required = false) Long buyerId,
                                           @RequestHeader(value = "X-Request-Id", required = false) String requestNo,
                                           @RequestBody(required = false) CartCheckoutRequest req) {
        return R.ok(marketService.checkoutCart(buyerId, requestNo,
                req == null ? null : req.getItemIds(),
                req == null ? null : req.getReceiverName(),
                req == null ? null : req.getReceiverPhone(),
                req == null ? null : req.getReceiverAddress()));
    }
}
