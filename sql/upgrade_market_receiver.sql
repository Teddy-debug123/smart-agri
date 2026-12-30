-- 订单收货信息与付款方式
-- 用法：mysql -h <host> -uroot -p -D agri_market < upgrade_market_receiver.sql
USE agri_market;

ALTER TABLE t_order
  ADD COLUMN receiver_name    VARCHAR(50)  NULL COMMENT '收件人' AFTER buyer_name,
  ADD COLUMN receiver_phone   VARCHAR(20)  NULL COMMENT '收件人手机号' AFTER receiver_name,
  ADD COLUMN receiver_address VARCHAR(255) NULL COMMENT '收货地址' AFTER receiver_phone,
  ADD COLUMN pay_method       VARCHAR(20)  NULL COMMENT '付款方式 ALIPAY/WECHAT' AFTER status;

SELECT id,order_no,product_name,receiver_name,receiver_phone,receiver_address,pay_method,status
FROM t_order ORDER BY id DESC LIMIT 5;
