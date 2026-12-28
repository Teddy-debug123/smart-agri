-- ============================================================
-- 农品商城：购物车 + 下单幂等 升级脚本
-- 适用：已经用旧版 smart_agri.sql 建过库的环境（本机 / 虚拟机都执行一次）
-- 全新安装不用跑这个，直接用最新 sql/smart_agri.sql 即可（里面已含这些改动）
-- ============================================================
USE agri_market;

-- 1) 订单表加幂等键 + 唯一索引：同一个 request_no 只可能落一张订单
ALTER TABLE t_order
  ADD COLUMN request_no VARCHAR(64) NULL COMMENT '幂等键，唯一索引保证同一请求只落一单' AFTER status,
  ADD UNIQUE KEY uk_request_no (request_no);

-- 2) 购物车表：一个买家 + 一个商品只有一条，重复加购累加数量
CREATE TABLE IF NOT EXISTS t_cart (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  buyer_id BIGINT NOT NULL COMMENT '买家（登录用户 id）',
  product_id BIGINT NOT NULL,
  quantity INT NOT NULL DEFAULT 1,
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_buyer_product (buyer_id, product_id)
) COMMENT '购物车表：一个买家 + 一个商品只有一条';
