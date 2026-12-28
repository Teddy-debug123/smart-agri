package com.agri.market.mapper;

import com.agri.market.entity.Order;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

public interface OrderMapper extends BaseMapper<Order> {

    @Select("SELECT product_name AS name, SUM(quantity) AS quantity, SUM(amount) AS amount " +
            "FROM t_order GROUP BY product_name ORDER BY amount DESC LIMIT 5")
    List<Map<String, Object>> selectHotProducts();
}
