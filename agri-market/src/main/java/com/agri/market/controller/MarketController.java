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

    @PostMapping("/orders")
    public R<Order> createOrder(@RequestBody Order req,
                                @RequestHeader(value = "X-Request-Id", required = false) String headerRequestNo) {
        String requestNo = headerRequestNo != null && !headerRequestNo.trim().isEmpty()
                ? headerRequestNo : req.getRequestNo();
        return R.ok(marketService.createOrder(req, requestNo));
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
        return R.ok(marketService.updateStatus(id, status));
    }

    @PostMapping("/orders/pay")
    public R<Map<String, Object>> payOrders(@RequestParam(value = "buyerId", required = false) Long buyerId,
                                            @RequestBody OrderPayRequest req) {
        return R.ok(marketService.payOrders(buyerId, req == null ? null : req.getOrderIds(),
                req == null ? null : req.getPayMethod()));
    }

    @GetMapping("/market/summary")
    public R<Map<String, Object>> summary() {
        Map<String, Object> map = new HashMap<>();
        List<Order> all = orderMapper.selectList(null);
        BigDecimal paid = BigDecimal.ZERO;
        BigDecimal pending = BigDecimal.ZERO;
        long paidCount = 0;
        for (Order o : all) {
            BigDecimal amount = o.getAmount() == null ? BigDecimal.ZERO : o.getAmount();
            int status = o.getStatus() == null ? 0 : o.getStatus();
            if (status == 1) {
                paid = paid.add(amount);
                paidCount++;
            } else if (status == 0) {
                pending = pending.add(amount);
            }
        }
        map.put("orderCount", all.size());
        map.put("salesAmount", paid);
        map.put("paidOrderCount", paidCount);
        map.put("pendingAmount", pending);
        map.put("hotProducts", orderMapper.selectHotProducts());
        map.put("productCount", productMapper.selectCount(new LambdaQueryWrapper<Product>()
                .eq(Product::getStatus, 1)));
        return R.ok(map);
    }
}
