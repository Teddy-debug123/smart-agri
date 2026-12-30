package com.agri.market.mapper;

import com.agri.market.entity.Order;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

public interface OrderMapper extends BaseMapper<Order> {

    @Select("SELECT p.name AS name, SUM(o.quantity) AS quantity, SUM(o.amount) AS amount " +
            "FROM t_order o JOIN t_product p ON p.id = o.product_id " +
            "WHERE p.status = 1 GROUP BY p.name ORDER BY amount DESC LIMIT 5")
    List<Map<String, Object>> selectHotProducts();

    @Select("SELECT * FROM t_order WHERE request_no = #{requestNo} LIMIT 1")
    Order selectByRequestNo(@Param("requestNo") String requestNo);

    @Select("SELECT * FROM t_order WHERE request_no LIKE CONCAT(#{prefix}, '%') ESCAPE '!' ORDER BY id")
    List<Order> selectByRequestPrefix(@Param("prefix") String prefix);
}
