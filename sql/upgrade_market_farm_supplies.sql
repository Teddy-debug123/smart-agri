-- 商城品类调整：由“卖蔬菜水果”改为“农资直供（农具 / 种子 / 灌溉装备）”
-- 用法：mysql -h <host> -uroot -p -D agri_market < upgrade_market_farm_supplies.sql
USE agri_market;

-- 1) 原有农产品统一下架（保留记录，历史订单仍可追溯）
UPDATE t_product SET status = 0 WHERE status = 1;

-- 2) 上架农资商品（farm_id 记归属基地/仓库，batch_id 为空表示非种植批次）
INSERT INTO t_product(farm_id,batch_id,name,price,unit,stock,description,status,create_time) VALUES
(1,NULL,'锰钢锄头',45.00,'把',120,'65Mn 锰钢锻造，锄草松土不卷刃，配 1.2m 槐木柄',1,NOW()),
(1,NULL,'加厚铁锹',58.00,'把',96,'60 锰钢方锹头，1.4m 木柄，挖土清粪都稳',1,NOW()),
(1,NULL,'背负式电动喷雾器',228.00,'台',40,'16L 药箱，锂电池双泵，果园大棚打药省力',1,NOW()),
(1,NULL,'农用独轮推车',198.00,'辆',28,'加厚斗身，实心胎过畦不压苗，载重 150kg',1,NOW()),
(1,NULL,'内镶贴片滴灌带',120.00,'卷',66,'16mm 贴片间距 30cm，一卷 300m，水肥一体省水 40%',1,NOW()),
(1,NULL,'郑单958玉米种',32.00,'袋',260,'国审品种，耐密抗倒，每亩用种 4kg',1,NOW()),
(1,NULL,'济麦22小麦种',165.00,'袋',88,'25kg 装，山东农科院选育，抗寒抗倒，黄淮海主推',1,NOW()),
(1,NULL,'津优35黄瓜种',12.00,'袋',150,'耐低温弱光，瓜条顺直，日光温室主栽品种',1,NOW());

SELECT id,name,price,unit,stock,status FROM t_product WHERE status = 1 ORDER BY id;
