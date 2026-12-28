package com.agri.market.mapper;

import com.agri.market.entity.CartItem;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

public interface CartMapper extends BaseMapper<CartItem> {

    /**
     * 已存在同一买家的同商品时，数量累加（原子更新，避免并发加购丢数量）
     */
    @Update("UPDATE t_cart SET quantity = quantity + #{qty}, update_time = NOW() " +
            "WHERE buyer_id = #{buyerId} AND product_id = #{productId}")
    int increase(@Param("buyerId") Long buyerId, @Param("productId") Long productId, @Param("qty") Integer qty);

    /**
     * 按购物车条目 id 改数量
     */
    @Update("UPDATE t_cart SET quantity = #{qty}, update_time = NOW() " +
            "WHERE id = #{id} AND buyer_id = #{buyerId}")
    int setQuantity(@Param("id") Long id, @Param("buyerId") Long buyerId, @Param("qty") Integer qty);
}
