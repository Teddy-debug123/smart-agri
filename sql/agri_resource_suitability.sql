-- =====================================================================
-- 农业数字底座：agri-resource（资源主服务）+ agri-suitability（适宜性评估服务）
-- 数据库分层：领域表 / 归档表 / 数据快照表 + 溯源版本与操作审计字段
-- 说明：保留原有 agri_data / agri_farm 基线库不删除，本脚本迁移其数据到新库
-- =====================================================================
SET NAMES utf8mb4;

-- ---------------------------------------------------------------------
-- 一、agri_resource：农业资源主微服务库
-- ---------------------------------------------------------------------
CREATE DATABASE IF NOT EXISTS agri_resource DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE agri_resource;

-- 1. 领域表：地块台账（聚合根 LandParcel）
DROP TABLE IF EXISTS t_land_parcel;
CREATE TABLE t_land_parcel (
  id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '地块ID（沿用原 farm_id 基线）',
  parcel_no VARCHAR(40) NOT NULL UNIQUE COMMENT '地块编码',
  farm_id BIGINT COMMENT '兼容原 farm_id',
  user_id BIGINT COMMENT '所属农户',
  name VARCHAR(80) NOT NULL COMMENT '地块/大棚名称',
  area DECIMAL(10,2) COMMENT '面积（亩）',
  address VARCHAR(150) COMMENT '地址',
  crop_type VARCHAR(50) COMMENT '当前主要作物',
  farm_type TINYINT COMMENT '1-大田 2-大棚 3-果园',
  soil_type VARCHAR(30) COMMENT '土壤类型',
  irrigation_type VARCHAR(30) COMMENT '灌溉方式',
  status TINYINT DEFAULT 1 COMMENT '1-启用 0-停用',
  longitude DECIMAL(10,6) COMMENT '经度',
  latitude DECIMAL(10,6) COMMENT '纬度',
  version INT NOT NULL DEFAULT 1 COMMENT '数据版本（乐观锁）',
  source VARCHAR(20) DEFAULT 'MANUAL' COMMENT '数据来源：BASELINE/MANUAL/IMPORT/API',
  trace_id VARCHAR(64) COMMENT '链路追踪ID',
  created_by VARCHAR(50) COMMENT '创建人',
  updated_by VARCHAR(50) COMMENT '更新人',
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  deleted TINYINT DEFAULT 0 COMMENT '逻辑删除：0-正常 1-删除',
  KEY idx_parcel_user (user_id),
  KEY idx_parcel_crop (crop_type),
  KEY idx_parcel_type (farm_type)
) COMMENT '地块台账领域表';

INSERT INTO t_land_parcel
(id, parcel_no, farm_id, user_id, name, area, address, crop_type, farm_type, soil_type, irrigation_type, status, longitude, latitude, version, source, created_by, updated_by, create_time, update_time)
VALUES
(1,'P20260001',1,1,'1号智能温室',12.50,'青岛市黄岛区张家楼街道','番茄',2,'壤土','水肥一体化',1,120.198000,35.965000,1,'BASELINE','system','system','2026-03-13 09:00:00','2026-03-13 09:00:00'),
(2,'P20260002',2,1,'2号露地菜田',8.00,'青岛市黄岛区张家楼街道','黄瓜',1,'砂壤土','滴灌',1,120.199000,35.966000,1,'BASELINE','system','system','2026-03-13 09:10:00','2026-03-13 09:10:00'),
(3,'P20260003',3,2,'东区蔬菜大棚',15.20,'青岛市即墨区移风店镇','生菜',2,'壤土','水肥一体化',1,120.447000,36.521000,1,'BASELINE','system','system','2026-04-03 08:40:00','2026-04-03 08:40:00'),
(4,'P20260004',4,3,'红富士苹果园',60.00,'青岛市平度市大泽山镇','苹果',3,'砂壤土','滴灌',1,119.958000,36.786000,1,'BASELINE','system','system','2026-05-19 10:20:00','2026-05-19 10:20:00');

-- 2. 领域表：土壤基础元数据
DROP TABLE IF EXISTS t_soil_metadata;
CREATE TABLE t_soil_metadata (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  parcel_id BIGINT NOT NULL COMMENT '地块ID',
  soil_type VARCHAR(30) COMMENT '土壤类型',
  ph DECIMAL(4,2) COMMENT '土壤pH',
  organic_matter DECIMAL(5,2) COMMENT '有机质（%）',
  nitrogen DECIMAL(10,2) COMMENT '碱解氮 mg/kg',
  phosphorus DECIMAL(10,2) COMMENT '有效磷 mg/kg',
  potassium DECIMAL(10,2) COMMENT '速效钾 mg/kg',
  moisture DECIMAL(5,2) COMMENT '土壤含水率（%）',
  sampling_depth VARCHAR(20) COMMENT '采样深度',
  sampling_time DATETIME COMMENT '采样时间',
  version INT NOT NULL DEFAULT 1 COMMENT '数据版本',
  source VARCHAR(20) DEFAULT 'MANUAL' COMMENT '数据来源',
  trace_id VARCHAR(64) COMMENT '链路追踪ID',
  created_by VARCHAR(50),
  updated_by VARCHAR(50),
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT DEFAULT 0,
  KEY idx_soil_parcel (parcel_id, sampling_time)
) COMMENT '土壤基础元数据领域表';

INSERT INTO t_soil_metadata
(parcel_id, soil_type, ph, organic_matter, nitrogen, phosphorus, potassium, moisture, sampling_depth, sampling_time, version, source, created_by, updated_by, create_time, update_time)
VALUES
(1,'壤土',6.60,2.40,95.00,42.00,160.00,45.00,'0-20cm','2026-12-20 09:00:00',1,'BASELINE','system','system','2026-12-20 10:00:00','2026-12-20 10:00:00'),
(2,'砂壤土',6.90,1.90,82.00,35.00,140.00,43.00,'0-20cm','2026-12-20 09:10:00',1,'BASELINE','system','system','2026-12-20 10:05:00','2026-12-20 10:05:00'),
(3,'壤土',6.30,2.70,110.00,48.00,175.00,52.00,'0-20cm','2026-12-20 09:20:00',1,'BASELINE','system','system','2026-12-20 10:10:00','2026-12-20 10:10:00'),
(4,'砂壤土',6.50,2.10,88.00,32.00,150.00,38.00,'0-30cm','2026-12-20 09:30:00',1,'BASELINE','system','system','2026-12-20 10:15:00','2026-12-20 10:15:00');

-- 3. 领域表：气象环境基础元数据
DROP TABLE IF EXISTS t_weather_metadata;
CREATE TABLE t_weather_metadata (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  parcel_id BIGINT NOT NULL COMMENT '地块ID',
  temperature DECIMAL(6,2) COMMENT '气温 ℃',
  humidity DECIMAL(6,2) COMMENT '空气湿度 %',
  rainfall DECIMAL(8,2) COMMENT '降雨量 mm',
  light_intensity DECIMAL(12,2) COMMENT '光照 lux',
  wind_speed DECIMAL(6,2) COMMENT '风速 m/s',
  co2 DECIMAL(10,2) COMMENT 'CO2 ppm',
  collect_time DATETIME NOT NULL COMMENT '采集时间',
  version INT NOT NULL DEFAULT 1,
  source VARCHAR(20) DEFAULT 'MANUAL',
  trace_id VARCHAR(64),
  created_by VARCHAR(50),
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_weather_parcel (parcel_id, collect_time)
) COMMENT '气象环境基础元数据领域表';

INSERT INTO t_weather_metadata
(parcel_id, temperature, humidity, rainfall, light_intensity, wind_speed, co2, collect_time, version, source, created_by)
VALUES
(1,25.00,53.60,0.00,22647.00,1.80,450.00,'2026-12-25 09:00:00',1,'BASELINE','system'),
(2,22.50,58.00,0.00,18000.00,2.00,430.00,'2026-12-25 09:00:00',1,'BASELINE','system'),
(3,25.30,52.70,0.00,21000.00,2.10,579.10,'2026-12-25 09:00:00',1,'BASELINE','system'),
(4,24.80,51.00,0.00,23001.40,2.40,420.00,'2026-12-25 09:00:00',1,'BASELINE','system');

-- 4. 领域表：指标元数据定义（统一口径与数据校验边界）
DROP TABLE IF EXISTS t_metric_definition;
CREATE TABLE t_metric_definition (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  metric_code VARCHAR(30) NOT NULL UNIQUE COMMENT '指标编码',
  metric_name VARCHAR(30) NOT NULL COMMENT '指标中文名（兼容原数据）',
  unit VARCHAR(16) COMMENT '单位',
  category VARCHAR(20) COMMENT 'ENV/SOIL/WEATHER',
  valid_min DECIMAL(14,2) COMMENT '有效下限',
  valid_max DECIMAL(14,2) COMMENT '有效上限',
  optimal_min DECIMAL(14,2) COMMENT '参考适宜下限',
  optimal_max DECIMAL(14,2) COMMENT '参考适宜上限',
  description VARCHAR(150),
  enabled TINYINT DEFAULT 1,
  version INT NOT NULL DEFAULT 1,
  source VARCHAR(20) DEFAULT 'SYSTEM',
  trace_id VARCHAR(64),
  created_by VARCHAR(50),
  updated_by VARCHAR(50),
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) COMMENT '指标元数据定义领域表';

INSERT INTO t_metric_definition
(metric_code, metric_name, unit, category, valid_min, valid_max, optimal_min, optimal_max, description, enabled, source, created_by, updated_by)
VALUES
('TEMP','温度','℃','ENV',-40,80,18,28,'空气温度',1,'SYSTEM','system','system'),
('HUMIDITY','湿度','%','ENV',0,100,55,80,'空气相对湿度',1,'SYSTEM','system','system'),
('SOIL_MOISTURE','土壤湿度','%','SOIL',0,100,38,65,'土壤含水率',1,'SYSTEM','system','system'),
('LIGHT','光照','lux','ENV',0,200000,15000,50000,'光照强度',1,'SYSTEM','system','system'),
('CO2','CO2','ppm','ENV',0,5000,400,800,'二氧化碳浓度',1,'SYSTEM','system','system'),
('SOIL_PH','土壤pH','','SOIL',0,14,5.8,7.0,'土壤酸碱度',1,'SYSTEM','system','system');

-- 5. 领域表：环境指标时序（迁移原 t_sensor_data 基线数据）
DROP TABLE IF EXISTS t_env_metric;
CREATE TABLE t_env_metric (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  parcel_id BIGINT NOT NULL COMMENT '地块ID',
  farm_id BIGINT COMMENT '兼容原 farm_id',
  device_no VARCHAR(50) NOT NULL DEFAULT 'MANUAL' COMMENT '设备编号',
  metric_code VARCHAR(30) NOT NULL COMMENT '指标编码',
  metric_name VARCHAR(30) NOT NULL COMMENT '指标名称',
  value DECIMAL(12,2) NOT NULL COMMENT '采集值',
  unit VARCHAR(16) COMMENT '单位',
  collect_time DATETIME NOT NULL COMMENT '采集时间',
  quality TINYINT DEFAULT 1 COMMENT '1-有效 0-异常',
  version INT NOT NULL DEFAULT 1 COMMENT '数据版本',
  source VARCHAR(20) DEFAULT 'SENSOR' COMMENT '数据来源：SENSOR/MANUAL/BASELINE_MIGRATION',
  trace_id VARCHAR(64) COMMENT '链路追踪ID',
  created_by VARCHAR(50) COMMENT '创建人',
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '入库时间',
  UNIQUE KEY uk_metric_idempotent (device_no, metric_code, collect_time),
  KEY idx_metric_parcel_time (parcel_id, metric_code, collect_time),
  KEY idx_metric_collect_time (collect_time)
) COMMENT '环境指标领域表';

-- 保留原有环境数据基线：从 agri_data.t_sensor_data 迁移 504 条历史采集数据
INSERT INTO t_env_metric
(parcel_id, farm_id, device_no, metric_code, metric_name, value, unit, collect_time, quality, version, source, created_by)
SELECT
  s.farm_id,
  s.farm_id,
  s.device_no,
  CASE s.metric
    WHEN '温度' THEN 'TEMP'
    WHEN '湿度' THEN 'HUMIDITY'
    WHEN '土壤湿度' THEN 'SOIL_MOISTURE'
    WHEN '光照' THEN 'LIGHT'
    WHEN 'CO2' THEN 'CO2'
    WHEN '土壤pH' THEN 'SOIL_PH'
    ELSE UPPER(s.metric)
  END,
  s.metric,
  s.value,
  s.unit,
  s.collect_time,
  1,
  1,
  'BASELINE_MIGRATION',
  'system'
FROM agri_data.t_sensor_data s;

-- 6. 归档表：地块历史版本归档
DROP TABLE IF EXISTS t_land_parcel_archive;
CREATE TABLE t_land_parcel_archive (
  archive_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  parcel_id BIGINT NOT NULL COMMENT '原地块ID',
  parcel_no VARCHAR(40),
  farm_id BIGINT,
  user_id BIGINT,
  name VARCHAR(80),
  area DECIMAL(10,2),
  address VARCHAR(150),
  crop_type VARCHAR(50),
  farm_type TINYINT,
  soil_type VARCHAR(30),
  irrigation_type VARCHAR(30),
  status TINYINT,
  longitude DECIMAL(10,6),
  latitude DECIMAL(10,6),
  version INT COMMENT '归档时的数据版本',
  source VARCHAR(20),
  trace_id VARCHAR(64),
  created_by VARCHAR(50),
  updated_by VARCHAR(50),
  create_time DATETIME,
  update_time DATETIME,
  archived_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '归档时间',
  archived_by VARCHAR(50) COMMENT '归档操作人',
  KEY idx_archive_parcel (parcel_id, version)
) COMMENT '地块台账归档表';

-- 7. 归档表：环境指标历史归档
DROP TABLE IF EXISTS t_env_metric_archive;
CREATE TABLE t_env_metric_archive (
  archive_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  original_id BIGINT COMMENT '原领域表ID',
  parcel_id BIGINT NOT NULL,
  farm_id BIGINT,
  device_no VARCHAR(50),
  metric_code VARCHAR(30),
  metric_name VARCHAR(30),
  value DECIMAL(12,2),
  unit VARCHAR(16),
  collect_time DATETIME,
  quality TINYINT,
  version INT,
  source VARCHAR(20),
  trace_id VARCHAR(64),
  created_by VARCHAR(50),
  create_time DATETIME,
  archived_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_env_archive_parcel_time (parcel_id, metric_code, collect_time)
) COMMENT '环境指标归档表';

-- 8. 快照表：资源基线数据快照（评估溯源/数据版本凭证）
DROP TABLE IF EXISTS t_resource_snapshot;
CREATE TABLE t_resource_snapshot (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  snapshot_no VARCHAR(48) NOT NULL UNIQUE COMMENT '快照编号',
  parcel_id BIGINT NOT NULL COMMENT '地块ID',
  version INT COMMENT '快照时地块数据版本',
  payload LONGTEXT NOT NULL COMMENT '地块+土壤+气象+环境指标统计快照 JSON',
  data_version VARCHAR(64) COMMENT '快照内容摘要（SHA-256）',
  checksum VARCHAR(64) COMMENT '数据校验和',
  source VARCHAR(30) COMMENT '快照来源：PARCEL_UPDATE/SCHEDULED/MANUAL/BASELINE_AUTO',
  trace_id VARCHAR(64),
  created_by VARCHAR(50),
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_snapshot_parcel_time (parcel_id, create_time)
) COMMENT '资源数据快照表';

-- 9. 领域表：适宜性评估结果关联绑定（弱耦合关联，不存评估明细）
DROP TABLE IF EXISTS t_suitability_binding;
CREATE TABLE t_suitability_binding (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  parcel_id BIGINT NOT NULL UNIQUE COMMENT '地块ID',
  assessment_id BIGINT COMMENT '评估ID（agri-suitability）',
  assessment_no VARCHAR(48) COMMENT '评估编号',
  crop_name VARCHAR(50) COMMENT '评估主作物',
  total_score DECIMAL(5,2) COMMENT '综合得分',
  grade VARCHAR(20) COMMENT '等级：EXCELLENT/GOOD/FAIR/POOR',
  risk_level VARCHAR(20) COMMENT '风险等级：LOW/MEDIUM/HIGH/CRITICAL',
  risk_count INT DEFAULT 0 COMMENT '风险数量',
  recommended_crop VARCHAR(50) COMMENT '推荐作物',
  zone_type VARCHAR(20) COMMENT '区划类型',
  evaluated_at DATETIME COMMENT '评估时间',
  assessment_version INT COMMENT '评估版本',
  source VARCHAR(30) COMMENT '回写来源：FEIGN/EVENT',
  trace_id VARCHAR(64),
  created_by VARCHAR(50),
  updated_by VARCHAR(50),
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_binding_assessment (assessment_no)
) COMMENT '适宜性评估结果关联绑定表';

-- 10. 操作审计表
DROP TABLE IF EXISTS t_operation_audit;
CREATE TABLE t_operation_audit (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  module VARCHAR(40) COMMENT '模块',
  action VARCHAR(60) COMMENT '操作动作',
  biz_id VARCHAR(64) COMMENT '业务主键',
  operator VARCHAR(50) COMMENT '操作人',
  trace_id VARCHAR(64) COMMENT '链路追踪ID',
  request_summary TEXT COMMENT '请求摘要',
  result VARCHAR(20) COMMENT 'SUCCESS/FAIL',
  error_msg VARCHAR(500),
  cost_ms BIGINT COMMENT '耗时ms',
  client_ip VARCHAR(64),
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_audit_module_time (module, create_time),
  KEY idx_audit_trace (trace_id)
) COMMENT '操作审计表';

-- 11. 领域事件发件箱（Outbox，保证事件可靠投递）
DROP TABLE IF EXISTS t_event_outbox;
CREATE TABLE t_event_outbox (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  event_id VARCHAR(64) NOT NULL UNIQUE COMMENT '事件ID',
  event_type VARCHAR(80) NOT NULL COMMENT '事件类型',
  routing_key VARCHAR(80) NOT NULL COMMENT 'MQ 路由键',
  payload LONGTEXT NOT NULL COMMENT '事件信封 JSON',
  status TINYINT NOT NULL DEFAULT 0 COMMENT '0-待投递 1-已投递 2-投递失败',
  retry_count INT NOT NULL DEFAULT 0,
  next_retry_time DATETIME COMMENT '下次重试时间',
  last_error VARCHAR(500),
  trace_id VARCHAR(64),
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_outbox_status_retry (status, next_retry_time)
) COMMENT '领域事件发件箱表';

-- 12. 事件消费幂等表
DROP TABLE IF EXISTS t_event_consume_log;
CREATE TABLE t_event_consume_log (
  event_id VARCHAR(64) PRIMARY KEY COMMENT '事件ID（唯一幂等键）',
  event_type VARCHAR(80),
  consumer VARCHAR(60),
  trace_id VARCHAR(64),
  consume_time DATETIME DEFAULT CURRENT_TIMESTAMP
) COMMENT '事件消费幂等记录表';

-- ---------------------------------------------------------------------
-- 二、agri_suitability：农业适宜性评估微服务库
-- ---------------------------------------------------------------------
CREATE DATABASE IF NOT EXISTS agri_suitability DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE agri_suitability;

-- 1. 领域表：作物适宜性参数知识库
DROP TABLE IF EXISTS t_crop_suitability_profile;
CREATE TABLE t_crop_suitability_profile (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  crop_code VARCHAR(40) NOT NULL UNIQUE COMMENT '作物编码',
  crop_name VARCHAR(50) NOT NULL UNIQUE COMMENT '作物名称',
  category VARCHAR(30) COMMENT '作物分类',
  temp_opt_min DECIMAL(8,2), temp_opt_max DECIMAL(8,2), temp_abs_min DECIMAL(8,2), temp_abs_max DECIMAL(8,2),
  humidity_opt_min DECIMAL(8,2), humidity_opt_max DECIMAL(8,2), humidity_abs_min DECIMAL(8,2), humidity_abs_max DECIMAL(8,2),
  soil_moisture_opt_min DECIMAL(8,2), soil_moisture_opt_max DECIMAL(8,2), soil_moisture_abs_min DECIMAL(8,2), soil_moisture_abs_max DECIMAL(8,2),
  light_opt_min DECIMAL(12,2), light_opt_max DECIMAL(12,2), light_abs_min DECIMAL(12,2), light_abs_max DECIMAL(12,2),
  ph_opt_min DECIMAL(4,2), ph_opt_max DECIMAL(4,2), ph_abs_min DECIMAL(4,2), ph_abs_max DECIMAL(4,2),
  co2_opt_min DECIMAL(10,2), co2_opt_max DECIMAL(10,2), co2_abs_min DECIMAL(10,2), co2_abs_max DECIMAL(10,2),
  om_opt_min DECIMAL(6,2), om_opt_max DECIMAL(6,2), om_abs_min DECIMAL(6,2), om_abs_max DECIMAL(6,2),
  weight_temp DECIMAL(4,3) DEFAULT 0.200 COMMENT '温度权重',
  weight_humidity DECIMAL(4,3) DEFAULT 0.100 COMMENT '空气湿度权重',
  weight_soil_moisture DECIMAL(4,3) DEFAULT 0.150 COMMENT '土壤湿度权重',
  weight_light DECIMAL(4,3) DEFAULT 0.150 COMMENT '光照权重',
  weight_ph DECIMAL(4,3) DEFAULT 0.150 COMMENT '土壤pH权重',
  weight_co2 DECIMAL(4,3) DEFAULT 0.100 COMMENT 'CO2权重',
  weight_om DECIMAL(4,3) DEFAULT 0.150 COMMENT '有机质权重',
  description VARCHAR(255),
  enabled TINYINT DEFAULT 1,
  version INT NOT NULL DEFAULT 1,
  created_by VARCHAR(50),
  updated_by VARCHAR(50),
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) COMMENT '作物适宜性参数领域表';

INSERT INTO t_crop_suitability_profile
(crop_code, crop_name, category,
 temp_opt_min, temp_opt_max, temp_abs_min, temp_abs_max,
 humidity_opt_min, humidity_opt_max, humidity_abs_min, humidity_abs_max,
 soil_moisture_opt_min, soil_moisture_opt_max, soil_moisture_abs_min, soil_moisture_abs_max,
 light_opt_min, light_opt_max, light_abs_min, light_abs_max,
 ph_opt_min, ph_opt_max, ph_abs_min, ph_abs_max,
 co2_opt_min, co2_opt_max, co2_abs_min, co2_abs_max,
 om_opt_min, om_opt_max, om_abs_min, om_abs_max,
 description, enabled, created_by, updated_by)
VALUES
('TOMATO','番茄','茄果类',
 18,28,8,38, 55,80,30,95, 38,65,25,80, 15000,50000,8000,70000, 5.8,7.0,5.0,7.8, 400,800,250,1500, 1.5,4.0,0.8,6.0,
 '喜温喜光，适宜大棚与水肥一体化栽培',1,'system','system'),
('CUCUMBER','黄瓜','瓜类',
 20,30,10,38, 60,85,35,95, 45,70,28,82, 15000,45000,8000,65000, 6.0,7.2,5.2,8.0, 400,900,250,1600, 1.5,4.0,0.8,6.0,
 '喜温湿，需水量较大，注意通风降湿防病',1,'system','system'),
('LETTUCE','生菜','叶菜类',
 15,24,5,32, 55,85,30,95, 40,65,25,80, 12000,35000,6000,55000, 6.0,7.0,5.0,7.8, 400,800,250,1500, 1.5,4.0,0.8,6.0,
 '喜冷凉，耐寒不耐热，适宜秋冬大棚种植',1,'system','system'),
('APPLE','苹果','果树类',
 12,26,2,36, 50,75,25,90, 35,60,22,78, 20000,60000,10000,80000, 5.5,7.0,4.8,7.8, 350,700,250,1400, 1.8,4.5,1.0,6.5,
 '喜光耐旱，昼夜温差大有利于糖分积累',1,'system','system');

-- 2. 领域表：适宜性评估聚合根
DROP TABLE IF EXISTS t_suitability_assessment;
CREATE TABLE t_suitability_assessment (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  assessment_no VARCHAR(48) NOT NULL UNIQUE COMMENT '评估编号',
  parcel_id BIGINT NOT NULL COMMENT '地块ID',
  farm_id BIGINT COMMENT '兼容原 farm_id',
  parcel_name VARCHAR(80) COMMENT '地块名称',
  current_crop VARCHAR(50) COMMENT '地块当前作物',
  primary_crop VARCHAR(50) COMMENT '本次评估主作物',
  total_score DECIMAL(5,2) COMMENT '综合得分（0-100）',
  grade VARCHAR(20) COMMENT '等级：EXCELLENT/GOOD/FAIR/POOR',
  risk_level VARCHAR(20) COMMENT '综合风险等级',
  risk_count INT DEFAULT 0,
  recommended_crop VARCHAR(50) COMMENT '推荐作物（排名第一）',
  zone_type VARCHAR(20) COMMENT '区划类型：OPTIMAL/SUITABLE/MARGINAL/UNSUITABLE',
  dimension_scores LONGTEXT COMMENT '各维度得分 JSON',
  crop_ranking LONGTEXT COMMENT '作物适宜性排名 JSON',
  advice VARCHAR(500) COMMENT '种植辅助决策建议',
  resource_data_version VARCHAR(64) COMMENT '资源基线数据版本',
  snapshot_id BIGINT COMMENT '资源快照ID',
  trigger_type VARCHAR(20) COMMENT '触发方式：MANUAL/EVENT/SCHEDULED/BATCH',
  baseline_json LONGTEXT COMMENT '评估时资源基线快照（溯源）',
  trace_id VARCHAR(64),
  source VARCHAR(20) DEFAULT 'agri-suitability',
  created_by VARCHAR(50),
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  version INT NOT NULL DEFAULT 1,
  deleted TINYINT DEFAULT 0,
  KEY idx_assess_parcel_time (parcel_id, create_time),
  KEY idx_assess_grade (grade),
  KEY idx_assess_risk (risk_level)
) COMMENT '适宜性评估领域表';

-- 3. 领域表：风险预警明细
DROP TABLE IF EXISTS t_suitability_risk;
CREATE TABLE t_suitability_risk (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  assessment_id BIGINT NOT NULL COMMENT '评估ID',
  parcel_id BIGINT NOT NULL,
  crop_name VARCHAR(50),
  risk_code VARCHAR(60) COMMENT '风险编码',
  risk_type VARCHAR(30) COMMENT '风险类型',
  level VARCHAR(20) COMMENT 'LOW/MEDIUM/HIGH/CRITICAL',
  metric_code VARCHAR(30),
  metric_name VARCHAR(30),
  current_value DECIMAL(12,2),
  threshold_desc VARCHAR(150) COMMENT '阈值描述',
  message VARCHAR(255),
  suggestion VARCHAR(255),
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_risk_assessment (assessment_id),
  KEY idx_risk_parcel (parcel_id, level)
) COMMENT '适宜性风险预警领域表';

-- 4. 事件消费幂等表
DROP TABLE IF EXISTS t_event_consume_log;
CREATE TABLE t_event_consume_log (
  event_id VARCHAR(64) PRIMARY KEY COMMENT '事件ID（唯一幂等键）',
  event_type VARCHAR(80),
  consumer VARCHAR(60),
  payload_hash VARCHAR(64),
  trace_id VARCHAR(64),
  status VARCHAR(20) DEFAULT 'DONE',
  error_msg VARCHAR(500),
  consume_time DATETIME DEFAULT CURRENT_TIMESTAMP
) COMMENT '事件消费幂等记录表';

-- 5. 命令接口幂等表（Idempotency-Key）
DROP TABLE IF EXISTS t_idempotent_record;
CREATE TABLE t_idempotent_record (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  idempotency_key VARCHAR(100) NOT NULL UNIQUE COMMENT '幂等键',
  request_type VARCHAR(50) COMMENT '请求类型',
  result_ref VARCHAR(100) COMMENT '结果引用（如 assessmentNo）',
  status VARCHAR(20) DEFAULT 'PROCESSING' COMMENT 'PROCESSING/DONE',
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) COMMENT '命令幂等记录表';

-- 6. 定时评估任务执行记录
DROP TABLE IF EXISTS t_schedule_task_log;
CREATE TABLE t_schedule_task_log (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  task_name VARCHAR(60) COMMENT '任务名称',
  trigger_type VARCHAR(20) COMMENT 'SCHEDULED/MANUAL',
  total_count INT DEFAULT 0,
  success_count INT DEFAULT 0,
  skipped_count INT DEFAULT 0,
  fail_count INT DEFAULT 0,
  start_time DATETIME,
  end_time DATETIME,
  cost_ms BIGINT,
  remark VARCHAR(500),
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP
) COMMENT '定时评估任务日志表';
