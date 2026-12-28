package com.agri.market.controller;

import cn.hutool.core.util.IdUtil;
import com.agri.common.exception.BizException;
import com.agri.common.result.R;
import com.agri.common.util.UserContext;
import com.agri.market.client.FarmClient;
import com.agri.market.client.UserClient;
import com.agri.market.entity.Order;
import com.agri.market.entity.Product;
import com.agri.market.mapper.OrderMapper;
import com.agri.market.mapper.ProductMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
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
    private FarmClient farmClient;

    @Autowired
    private UserClient userClient;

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
     * 下单：远程获取买家信息与批次所属地块，校验库存并扣减
     */
    @PostMapping("/orders")
    public R<Order> createOrder(@RequestBody Order req) {
        if (req.getProductId() == null || req.getQuantity() == null || req.getQuantity() <= 0) {
            throw new BizException("商品与购买数量不能为空");
        }
        Product product = productMapper.selectById(req.getProductId());
        if (product == null || product.getStatus() == null || product.getStatus() != 1) {
            throw new BizException("商品不存在或已下架");
        }
        if (product.getStock() < req.getQuantity()) {
            throw new BizException("库存不足，当前库存 " + product.getStock());
        }

        Long buyerId = UserContext.getUserId() != null ? UserContext.getUserId() : req.getBuyerId();
        if (buyerId == null) {
            throw new BizException("请先登录或指定买家");
        }
        String buyerName = req.getBuyerName();
        try {
            Map<String, Object> user = userClient.user(buyerId).getData();
            if (user != null && user.get("realName") != null) {
                buyerName = String.valueOf(user.get("realName"));
            }
        } catch (Exception e) {
            if (buyerName == null) {
                buyerName = "用户" + buyerId;
            }
        }

        product.setStock(product.getStock() - req.getQuantity());
        productMapper.updateById(product);

        Order order = new Order();
        order.setOrderNo("AG" + IdUtil.getSnowflakeNextIdStr());
        order.setProductId(product.getId());
        order.setProductName(product.getName());
        order.setBuyerId(buyerId);
        order.setBuyerName(buyerName);
        order.setQuantity(req.getQuantity());
        order.setAmount(product.getPrice().multiply(BigDecimal.valueOf(req.getQuantity())));
        order.setStatus(0);
        order.setCreateTime(LocalDateTime.now());
        orderMapper.insert(order);
        return R.ok(order);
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
