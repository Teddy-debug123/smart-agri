package com.agri.market.mapper;

import com.agri.market.entity.Product;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

public interface ProductMapper extends BaseMapper<Product> {

    /**
     * 原子扣库存：库存够才扣，返回 0 表示库存不足（并发下单不会超卖）
     */
    @Update("UPDATE t_product SET stock = stock - #{qty} WHERE id = #{id} AND status = 1 AND stock >= #{qty}")
    int deductStock(@Param("id") Long id, @Param("qty") Integer qty);
}
