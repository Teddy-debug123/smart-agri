package com.agri.market.mapper;

import com.agri.market.entity.Order;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

public interface OrderMapper extends BaseMapper<Order> {

    @Select("SELECT product_name AS name, SUM(quantity) AS quantity, SUM(amount) AS amount " +
            "FROM t_order GROUP BY product_name ORDER BY amount DESC LIMIT 5")
    List<Map<String, Object>> selectHotProducts();

    /**
     * 按幂等键查订单，用于幂等重放
     */
    @Select("SELECT * FROM t_order WHERE request_no = #{requestNo} LIMIT 1")
    Order selectByRequestNo(@Param("requestNo") String requestNo);

    /**
     * 按幂等键前缀批量查（购物车结算是一批订单，键为「批次键#商品id」）
     */
    @Select("SELECT * FROM t_order WHERE request_no LIKE CONCAT(#{prefix}, '%') ESCAPE '!' ORDER BY id")
    List<Order> selectByRequestPrefix(@Param("prefix") String prefix);
}
