package com.agri.market.controller;

import com.agri.common.result.R;
import com.agri.market.dto.CartAddRequest;
import com.agri.market.dto.CartCheckoutRequest;
import com.agri.market.dto.CartItemView;
import com.agri.market.service.MarketService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 购物车接口
 *
 * 演示时没登录也可以带 buyerId 参数，登录后以 token 里的用户为准。
 */
@RestController
@RequestMapping("/cart")
public class CartController {

    @Autowired
    private MarketService marketService;

    /** 加入购物车：同一商品重复加购累加数量 */
    @PostMapping("/items")
    public R<CartItemView> add(@RequestBody CartAddRequest req) {
        return R.ok(marketService.addToCart(req.getBuyerId(), req.getProductId(), req.getQuantity()));
    }

    /** 购物车列表（含商品价格、库存、小计、合计） */
    @GetMapping
    public R<Map<String, Object>> list(@RequestParam(value = "buyerId", required = false) Long buyerId) {
        return R.ok(marketService.listCart(buyerId));
    }

    /** 改数量：quantity <= 0 等价于删除 */
    @PutMapping("/items/{id}")
    public R<Map<String, Object>> update(@PathVariable("id") Long id,
                                         @RequestParam("quantity") Integer quantity,
                                         @RequestParam(value = "buyerId", required = false) Long buyerId) {
        return R.ok(marketService.updateCartQuantity(buyerId, id, quantity));
    }

    /** 删除一行 */
    @DeleteMapping("/items/{id}")
    public R<Map<String, Object>> remove(@PathVariable("id") Long id,
                                         @RequestParam(value = "buyerId", required = false) Long buyerId) {
        return R.ok(marketService.removeCartItem(buyerId, id));
    }

    /** 清空购物车 */
    @DeleteMapping
    public R<Map<String, Object>> clear(@RequestParam(value = "buyerId", required = false) Long buyerId) {
        return R.ok(marketService.clearCart(buyerId));
    }

    /**
     * 购物车结算（幂等）：一件商品生成一条订单，整批一个事务，成功后只删除已结算的条目
     * body 传 {"itemIds":[1,2]} 表示只结算勾选的条目，不传则整车结算
     * 幂等键：请求头 X-Request-Id
     */
    @PostMapping("/checkout")
    public R<Map<String, Object>> checkout(@RequestParam(value = "buyerId", required = false) Long buyerId,
                                           @RequestHeader(value = "X-Request-Id", required = false) String requestNo,
                                           @RequestBody(required = false) CartCheckoutRequest req) {
        return R.ok(marketService.checkoutCart(buyerId, requestNo, req == null ? null : req.getItemIds()));
    }
}
