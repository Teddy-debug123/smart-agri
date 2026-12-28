package com.agri.market.controller;

import com.agri.common.exception.BizException;
import com.agri.common.result.R;
import com.agri.market.client.FarmClient;
import com.agri.market.entity.Order;
import com.agri.market.entity.Product;
import com.agri.market.dto.OrderPayRequest;
import com.agri.market.mapper.OrderMapper;
import com.agri.market.mapper.ProductMapper;
import com.agri.market.service.MarketService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
public class MarketController {

    @Autowired
    private ProductMapper productMapper;

    @Autowired
    private OrderMapper orderMapper;

    @Autowired
    private MarketService marketService;

    @Autowired
    private FarmClient farmClient;

    @GetMapping("/products")
    public R<List<Product>> products(@RequestParam(value = "farmId", required = false) Long farmId,
                                     @RequestParam(value = "name", required = false) String name) {
        return R.ok(productMapper.selectList(new LambdaQueryWrapper<Product>()
                .eq(farmId != null, Product::getFarmId, farmId)
                .like(name != null && !name.isEmpty(), Product::getName, name)
                .eq(Product::getStatus, 1)
                .orderByDesc(Product::getId)));
    }

    @PostMapping("/products")
    public R<Product> addProduct(@RequestBody Product product) {
        if (product.getName() == null || product.getFarmId() == null || product.getPrice() == null) {
            throw new BizException("名称、地块、价格不能为空");
        }
        // 远程校验地块是否存在
        try {
            farmClient.farm(product.getFarmId());
        } catch (Exception e) {
            throw new BizException("地块不存在或农场服务不可用");
        }
        product.setId(null);
        if (product.getStatus() == null) {
            product.setStatus(1);
        }
        if (product.getStock() == null) {
            product.setStock(0);
        }
        productMapper.insert(product);
        return R.ok(product);
    }

    /**
     * 立即下单（幂等）
     *
     * 幂等键：请求头 X-Request-Id，或 body 里的 requestNo；
     * 都不传时服务端按「买家 + 商品 + 数量 + 30 秒窗口」自动生成，前端连点也只会成一单。
     */
    @PostMapping("/orders")
    public R<Order> createOrder(@RequestBody Order req,
                                @RequestHeader(value = "X-Request-Id", required = false) String headerRequestNo) {
        String requestNo = headerRequestNo != null && !headerRequestNo.trim().isEmpty()
                ? headerRequestNo : req.getRequestNo();
        return R.ok(marketService.createOrder(req.getBuyerId(), req.getProductId(), req.getQuantity(),
                req.getBuyerName(), requestNo));
    }

    @GetMapping("/orders")
    public R<List<Order>> orders(@RequestParam(value = "buyerId", required = false) Long buyerId) {
        return R.ok(orderMapper.selectList(new LambdaQueryWrapper<Order>()
                .eq(buyerId != null, Order::getBuyerId, buyerId)
                .orderByDesc(Order::getCreateTime)
                .last("limit 100")));
    }

    @PutMapping("/orders/{id}/status")
    public R<Order> updateOrderStatus(@PathVariable("id") Long id, @RequestParam("status") Integer status) {
        Order order = orderMapper.selectById(id);
        if (order == null) {
            throw new BizException("订单不存在");
        }
        order.setStatus(status);
        orderMapper.updateById(order);
        return R.ok(order);
    }

    /**
     * 订单付款：body {"orderIds":[1,2]}，只把待付款的订单改成已付款，已付款的会被跳过
     */
    @PostMapping("/orders/pay")
    public R<Map<String, Object>> payOrders(@RequestParam(value = "buyerId", required = false) Long buyerId,
                                            @RequestBody OrderPayRequest req) {
        return R.ok(marketService.payOrders(buyerId, req == null ? null : req.getOrderIds()));
    }

    @GetMapping("/market/summary")
    public R<Map<String, Object>> summary() {
        Map<String, Object> map = new HashMap<>();
        List<Order> all = orderMapper.selectList(null);
        BigDecimal total = all.stream()
                .map(Order::getAmount)
                .filter(a -> a != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        map.put("orderCount", all.size());
        map.put("salesAmount", total);
        map.put("hotProducts", orderMapper.selectHotProducts());
        map.put("productCount", productMapper.selectCount(new LambdaQueryWrapper<Product>()
                .eq(Product::getStatus, 1)));
        return R.ok(map);
    }
}
