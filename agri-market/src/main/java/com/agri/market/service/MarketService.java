package com.agri.market.service;

import cn.hutool.core.util.IdUtil;
import cn.hutool.crypto.digest.DigestUtil;
import com.agri.common.exception.BizException;
import com.agri.common.util.UserContext;
import com.agri.market.client.UserClient;
import com.agri.market.dto.CartItemView;
import com.agri.market.entity.CartItem;
import com.agri.market.entity.Order;
import com.agri.market.entity.Product;
import com.agri.market.mapper.CartMapper;
import com.agri.market.mapper.OrderMapper;
import com.agri.market.mapper.ProductMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
public class MarketService {

    private static final long AUTO_KEY_WINDOW_MS = 30_000L;

    private static final int MAX_KEY_LENGTH = 64;

    @Autowired
    private ProductMapper productMapper;

    @Autowired
    private OrderMapper orderMapper;

    @Autowired
    private CartMapper cartMapper;

    @Autowired
    private UserClient userClient;

    @Transactional(rollbackFor = Exception.class)
    public CartItemView addToCart(Long buyerParam, Long productId, Integer quantity) {
        Long buyerId = currentBuyer(buyerParam);
        if (productId == null) {
            throw new BizException("商品不能为空");
        }
        int qty = quantity == null ? 1 : quantity;
        if (qty <= 0) {
            throw new BizException("购买数量必须大于 0");
        }
        Product product = requireOnSaleProduct(productId);

        CartItem exist = cartMapper.selectOne(new LambdaQueryWrapper<CartItem>()
                .eq(CartItem::getBuyerId, buyerId)
                .eq(CartItem::getProductId, productId));
        int finalQty = qty + (exist == null ? 0 : exist.getQuantity());
        checkStock(product, finalQty);

        if (exist == null) {
            CartItem item = new CartItem();
            item.setBuyerId(buyerId);
            item.setProductId(productId);
            item.setQuantity(qty);
            try {
                cartMapper.insert(item);
                return toView(item, product);
            } catch (DuplicateKeyException e) {

                cartMapper.increase(buyerId, productId, qty);
            }
        } else {
            cartMapper.setQuantity(exist.getId(), buyerId, finalQty);
        }
        CartItem latest = cartMapper.selectOne(new LambdaQueryWrapper<CartItem>()
                .eq(CartItem::getBuyerId, buyerId)
                .eq(CartItem::getProductId, productId));
        return toView(latest, product);
    }

    public Map<String, Object> listCart(Long buyerParam) {
        Long buyerId = currentBuyer(buyerParam);
        List<CartItem> items = cartMapper.selectList(new LambdaQueryWrapper<CartItem>()
                .eq(CartItem::getBuyerId, buyerId)
                .orderByDesc(CartItem::getId));
        if (items.isEmpty()) {
            Map<String, Object> empty = new HashMap<>();
            empty.put("items", new ArrayList<CartItemView>());
            empty.put("totalAmount", BigDecimal.ZERO);
            empty.put("totalQuantity", 0);
            return empty;
        }
        Set<Long> productIds = items.stream().map(CartItem::getProductId).collect(Collectors.toCollection(LinkedHashSet::new));
        Map<Long, Product> products = productMapper.selectBatchIds(productIds).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity(), (a, b) -> a));

        List<CartItemView> views = items.stream()
                .map(i -> toView(i, products.get(i.getProductId())))
                .collect(Collectors.toList());
        BigDecimal total = views.stream()
                .map(v -> v.getAmount() == null ? BigDecimal.ZERO : v.getAmount())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        int totalQty = views.stream().mapToInt(v -> v.getQuantity() == null ? 0 : v.getQuantity()).sum();

        Map<String, Object> map = new HashMap<>();
        map.put("items", views);
        map.put("totalAmount", total);
        map.put("totalQuantity", totalQty);
        return map;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateCartQuantity(Long buyerParam, Long itemId, Integer quantity) {
        Long buyerId = currentBuyer(buyerParam);
        CartItem item = cartMapper.selectById(itemId);
        if (item == null || !buyerId.equals(item.getBuyerId())) {
            throw new BizException("购物车中不存在该商品");
        }
        int qty = quantity == null ? 0 : quantity;
        if (qty <= 0) {
            cartMapper.deleteById(itemId);
            return listCart(buyerId);
        }
        checkStock(requireOnSaleProduct(item.getProductId()), qty);
        cartMapper.setQuantity(itemId, buyerId, qty);
        return listCart(buyerId);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> removeCartItem(Long buyerParam, Long itemId) {
        Long buyerId = currentBuyer(buyerParam);
        CartItem item = cartMapper.selectById(itemId);
        if (item != null && buyerId.equals(item.getBuyerId())) {
            cartMapper.deleteById(itemId);
        }
        return listCart(buyerId);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> clearCart(Long buyerParam) {
        Long buyerId = currentBuyer(buyerParam);
        cartMapper.delete(new LambdaQueryWrapper<CartItem>().eq(CartItem::getBuyerId, buyerId));
        return listCart(buyerId);
    }

    @Transactional(rollbackFor = Exception.class)
    public Order createOrder(Order req, String requestNo) {
        if (req == null || req.getProductId() == null || req.getQuantity() == null || req.getQuantity() <= 0) {
            throw new BizException("商品与购买数量不能为空");
        }
        Long buyerId = currentBuyer(req.getBuyerId());
        Long productId = req.getProductId();
        Integer quantity = req.getQuantity();
        String key = resolveKey(requestNo, buyerId + ":" + productId + ":" + quantity);

        Order old = orderMapper.selectByRequestNo(key);
        if (old != null) {
            log.info("幂等命中，直接返回原订单：requestNo={}, orderNo={}", key, old.getOrderNo());
            old.setReplayed(true);
            return old;
        }

        validateReceiver(req.getReceiverName(), req.getReceiverPhone(), req.getReceiverAddress());
        Product product = requireOnSaleProduct(productId);
        checkStock(product, quantity);
        String finalBuyerName = resolveBuyerName(buyerId, req.getBuyerName());

        Order order = insertOrderIfAbsent(buildOrder(product, buyerId, finalBuyerName, quantity, key,
                req.getReceiverName(), req.getReceiverPhone(), req.getReceiverAddress()));
        if (Boolean.TRUE.equals(order.getReplayed())) {
            return order;
        }
        deductStock(product, quantity);
        return order;
    }

    @Transactional(rollbackFor = Exception.class)
    public Order updateStatus(Long orderId, Integer status) {
        if (orderId == null || status == null || status < 0 || status > 2) {
            throw new BizException("订单状态不合法");
        }
        Order order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BizException("订单不存在");
        }
        int current = order.getStatus() == null ? 0 : order.getStatus();
        if (current == status) {
            return order;
        }
        if (status == 2 && current != 2) {
            int qty = order.getQuantity() == null ? 0 : order.getQuantity();
            if (qty > 0) {
                productMapper.restoreStock(order.getProductId(), qty);
                log.info("订单取消回补库存：orderNo={}, productId={}, qty={}", order.getOrderNo(), order.getProductId(), qty);
            }
        }
        order.setStatus(status);
        orderMapper.updateById(order);
        return order;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> payOrders(Long buyerParam, List<Long> orderIds, String payMethod) {
        Long buyerId = currentBuyer(buyerParam);
        List<Long> ids = orderIds == null ? new ArrayList<>() : orderIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        if (ids.isEmpty()) {
            throw new BizException("先勾选要付款的订单");
        }

        List<Order> picked = orderMapper.selectList(new LambdaQueryWrapper<Order>()
                .eq(Order::getBuyerId, buyerId)
                .in(Order::getId, ids));
        if (picked.isEmpty()) {
            throw new BizException("订单不存在或不属于当前账号");
        }

        List<Order> payable = picked.stream()
                .filter(o -> o.getStatus() != null && o.getStatus() == 0)
                .collect(Collectors.toList());
        Map<String, Object> result = new HashMap<>();
        if (payable.isEmpty()) {
            result.put("paidCount", 0);
            result.put("amount", BigDecimal.ZERO);
            result.put("message", "勾选的订单都已付款，不需要重复支付");
            return result;
        }

        BigDecimal amount = payable.stream()
                .map(o -> o.getAmount() == null ? BigDecimal.ZERO : o.getAmount())
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<Long> payableIds = payable.stream().map(Order::getId).collect(Collectors.toList());
        LambdaUpdateWrapper<Order> update = new LambdaUpdateWrapper<Order>()
                .in(Order::getId, payableIds)
                .eq(Order::getBuyerId, buyerId)
                .eq(Order::getStatus, 0)
                .set(Order::getStatus, 1);
        if (payMethod != null && !payMethod.trim().isEmpty()) {
            update.set(Order::getPayMethod, payMethod.trim().toUpperCase());
        }
        int updated = orderMapper.update(null, update);

        log.info("订单付款：buyerId={}, 勾选 {} 单, 待付款 {} 单, 实际更新 {} 单, 金额 {}",
                buyerId, ids.size(), payableIds.size(), updated, amount);
        result.put("paidCount", updated);
        result.put("amount", amount);
        result.put("message", "付款成功 " + updated + " 单");
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> checkoutCart(Long buyerParam, String requestNo, List<Long> itemIds,
                                            String receiverName, String receiverPhone, String receiverAddress) {
        Long buyerId = currentBuyer(buyerParam);
        List<Long> ids = itemIds == null ? new ArrayList<>() : itemIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .sorted()
                .collect(Collectors.toList());
        String seed = "cart:" + buyerId + (ids.isEmpty() ? "" : ":" + ids);
        String batchKey = resolveKey(requestNo, seed);

        List<Order> done = orderMapper.selectByRequestPrefix(escapeLike(baseKey(batchKey) + "#"));
        if (!done.isEmpty()) {
            done.forEach(o -> o.setReplayed(true));
            log.info("购物车结算幂等命中，返回原订单 {} 条：batchKey={}", done.size(), batchKey);
            return cartResult(done);
        }

        validateReceiver(receiverName, receiverPhone, receiverAddress);

        LambdaQueryWrapper<CartItem> wrapper = new LambdaQueryWrapper<CartItem>()
                .eq(CartItem::getBuyerId, buyerId)
                .in(!ids.isEmpty(), CartItem::getId, ids)
                .orderByAsc(CartItem::getId);
        List<CartItem> items = cartMapper.selectList(wrapper);
        if (items.isEmpty()) {
            throw new BizException("购物车是空的，先加购再结算");
        }

        String buyerName = resolveBuyerName(buyerId, null);

        List<Order> orders = new ArrayList<>();
        boolean hasNew = false;
        for (CartItem item : items) {
            String itemKey = itemKey(batchKey, item.getProductId());
            Order old = orderMapper.selectByRequestNo(itemKey);
            if (old != null) {
                old.setReplayed(true);
                orders.add(old);
                continue;
            }
            Product product = requireOnSaleProduct(item.getProductId());
            checkStock(product, item.getQuantity());
            Order order = insertOrderIfAbsent(buildOrder(product, buyerId, buyerName, item.getQuantity(), itemKey,
                    receiverName, receiverPhone, receiverAddress));
            orders.add(order);
            if (Boolean.TRUE.equals(order.getReplayed())) {
                continue;
            }
            deductStock(product, item.getQuantity());
            hasNew = true;
        }

        if (hasNew) {
            if (ids.isEmpty()) {
                cartMapper.delete(new LambdaQueryWrapper<CartItem>().eq(CartItem::getBuyerId, buyerId));
            } else {
                cartMapper.deleteBatchIds(ids);
            }
        }
        log.info("购物车结算完成：buyerId={}, 勾选 {} 条, 订单 {} 条", buyerId, ids.size(), orders.size());
        return cartResult(orders);
    }

    private Map<String, Object> cartResult(List<Order> orders) {
        BigDecimal total = orders.stream()
                .map(o -> o.getAmount() == null ? BigDecimal.ZERO : o.getAmount())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        boolean allReplayed = orders.stream().allMatch(o -> Boolean.TRUE.equals(o.getReplayed()));

        Map<String, Object> map = new HashMap<>();
        map.put("orders", orders);
        map.put("orderCount", orders.size());
        map.put("totalAmount", total);
        map.put("replayed", allReplayed);
        return map;
    }

    private Order buildOrder(Product product, Long buyerId, String buyerName, Integer quantity, String requestNo,
                             String receiverName, String receiverPhone, String receiverAddress) {
        Order order = new Order();
        order.setOrderNo("AG" + IdUtil.getSnowflakeNextIdStr());
        order.setProductId(product.getId());
        order.setProductName(product.getName());
        order.setBuyerId(buyerId);
        order.setBuyerName(buyerName);
        order.setQuantity(quantity);
        order.setAmount(product.getPrice().multiply(BigDecimal.valueOf(quantity)));
        order.setStatus(0);
        order.setReceiverName(receiverName.trim());
        order.setReceiverPhone(receiverPhone.trim());
        order.setReceiverAddress(receiverAddress.trim());
        order.setCreateTime(LocalDateTime.now());
        order.setRequestNo(requestNo);
        return order;
    }

    private void validateReceiver(String receiverName, String receiverPhone, String receiverAddress) {
        if (receiverName == null || receiverName.trim().isEmpty()) {
            throw new BizException("请填写收件人姓名");
        }
        if (receiverPhone == null || receiverPhone.trim().isEmpty()) {
            throw new BizException("请填写收货手机号");
        }
        String phone = receiverPhone.trim();
        if (!phone.matches("^1[3-9]\\d{9}$")) {
            throw new BizException("请填写正确的手机号");
        }
        if (receiverAddress == null || receiverAddress.trim().length() < 6) {
            throw new BizException("请填写完整的收货地址");
        }
        if (receiverAddress.trim().length() > 200) {
            throw new BizException("收货地址请控制在 200 字以内");
        }
    }

    private Order insertOrderIfAbsent(Order order) {
        try {
            orderMapper.insert(order);
            return order;
        } catch (DuplicateKeyException e) {
            Order dup = orderMapper.selectByRequestNo(order.getRequestNo());
            if (dup == null) {
                throw new BizException("下单失败，请重试");
            }
            log.info("并发幂等命中，返回已存在订单：requestNo={}, orderNo={}", order.getRequestNo(), dup.getOrderNo());
            dup.setReplayed(true);
            return dup;
        }
    }

    private void deductStock(Product product, Integer quantity) {
        int rows = productMapper.deductStock(product.getId(), quantity);
        if (rows == 0) {
            throw new BizException("库存不足，当前库存 " + product.getStock());
        }
    }

    private Product requireOnSaleProduct(Long productId) {
        Product product = productMapper.selectById(productId);
        if (product == null || product.getStatus() == null || product.getStatus() != 1) {
            throw new BizException("商品不存在或已下架");
        }
        return product;
    }

    private void checkStock(Product product, Integer quantity) {
        if (product.getStock() == null || product.getStock() < quantity) {
            throw new BizException("库存不足，当前库存 " + product.getStock());
        }
    }

    private CartItemView toView(CartItem item, Product product) {
        CartItemView view = new CartItemView();
        view.setId(item.getId());
        view.setProductId(item.getProductId());
        view.setQuantity(item.getQuantity());
        if (product == null) {
            view.setProductName("商品已删除");
            view.setOnSale(false);
            view.setAmount(BigDecimal.ZERO);
            return view;
        }
        view.setProductName(product.getName());
        view.setUnit(product.getUnit());
        view.setPrice(product.getPrice());
        view.setStock(product.getStock());
        view.setOnSale(product.getStatus() != null && product.getStatus() == 1);
        view.setAmount(product.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
        return view;
    }

    private Long currentBuyer(Long buyerParam) {
        Long uid = UserContext.getUserId();
        Long buyerId = uid != null ? uid : buyerParam;
        if (buyerId == null) {
            throw new BizException("请先登录或指定买家");
        }
        return buyerId;
    }

    private String resolveBuyerName(Long buyerId, String fallback) {
        try {
            Map<String, Object> user = userClient.user(buyerId).getData();
            if (user != null && user.get("realName") != null) {
                return String.valueOf(user.get("realName"));
            }
        } catch (Exception e) {
            log.debug("查询买家信息失败，使用兜底名称：{}", e.getMessage());
        }
        return fallback != null ? fallback : "用户" + buyerId;
    }

    private String resolveKey(String requestNo, String contentSeed) {
        String key = requestNo == null ? null : requestNo.trim();
        if (key != null && !key.isEmpty()) {
            if (key.length() > MAX_KEY_LENGTH) {
                throw new BizException("幂等键请控制在 " + MAX_KEY_LENGTH + " 个字符以内");
            }
            return key;
        }
        long bucket = System.currentTimeMillis() / AUTO_KEY_WINDOW_MS;
        return "auto-" + DigestUtil.md5Hex(contentSeed + ":" + bucket);
    }

    private String itemKey(String batchKey, Long productId) {
        return baseKey(batchKey) + "#" + productId;
    }

    private String baseKey(String batchKey) {
        return batchKey.length() > 40 ? DigestUtil.md5Hex(batchKey) : batchKey;
    }

    private String escapeLike(String raw) {
        return raw.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }
}
