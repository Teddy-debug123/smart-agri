-- =====================================================================
-- 智慧农业新增域：作物环境胁迫诊断（agri-stress） + 温室环境推演（agri-env-forecast）
-- 依赖已有库：agri_resource / agri_user
-- 执行顺序：先执行 smart_agri.sql、agri_resource_suitability.sql，再执行本脚本
-- =====================================================================

-- ---------------------------------------------------------------
-- 1. agri-stress：作物环境胁迫诊断域
-- ---------------------------------------------------------------
CREATE DATABASE IF NOT EXISTS agri_stress DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE agri_stress;

DROP TABLE IF EXISTS t_stress_diagnosis;
CREATE TABLE t_stress_diagnosis (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  diagnosis_no VARCHAR(40) NOT NULL COMMENT '诊断编号',
  parcel_id BIGINT NOT NULL COMMENT '地块ID（与传感时序 parcel_id 对齐）',
  crop_name VARCHAR(50) COMMENT '作物',
  growth_stage VARCHAR(30) COMMENT '生育期',
  mode VARCHAR(16) NOT NULL DEFAULT 'REALTIME' COMMENT 'REALTIME/RETRO/PREDICT',
  window_start DATETIME NOT NULL COMMENT '分析窗口开始',
  window_end DATETIME NOT NULL COMMENT '分析窗口结束',
  stress_level VARCHAR(16) NOT NULL DEFAULT 'NONE' COMMENT 'NONE/LOW/MEDIUM/HIGH',
  dominant_type VARCHAR(24) COMMENT '主导胁迫类型',
  accumulated_minutes INT NOT NULL DEFAULT 0 COMMENT '累积胁迫时长（分钟）',
  accumulate_index DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT '累积胁迫指数',
  instant_exceeded TINYINT NOT NULL DEFAULT 0 COMMENT '是否存在瞬时超限',
  root_cause VARCHAR(24) COMMENT 'NATURAL_WEATHER/DEVICE_INACTIVE/MIXED/UNKNOWN',
  data_quality VARCHAR(24) DEFAULT 'OK' COMMENT 'OK/DRIFT_FILTERED',
  summary VARCHAR(500) COMMENT '诊断摘要',
  evidence_json TEXT COMMENT '证据链（阈值/峰值/设备状态）',
  metric_ids VARCHAR(500) COMMENT '绑定原始时序主键区间',
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_diagnosis_no (diagnosis_no),
  KEY idx_parcel_time (parcel_id, window_end)
) COMMENT '胁迫诊断记录（命令侧写入，查询侧读模型）';

DROP TABLE IF EXISTS t_stress_event;
CREATE TABLE t_stress_event (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  diagnosis_id BIGINT NOT NULL,
  stress_type VARCHAR(24) NOT NULL COMMENT 'HEAT/DROUGHT/HIGH_LIGHT/LOW_LIGHT/HUMID_STUFFY',
  stress_level VARCHAR(16) NOT NULL COMMENT 'NONE/LOW/MEDIUM/HIGH',
  accumulated_minutes INT NOT NULL DEFAULT 0,
  peak_value DECIMAL(12,2),
  threshold_value DECIMAL(12,2),
  exceed_ratio DECIMAL(8,3) DEFAULT 0,
  root_cause VARCHAR(24),
  started_at DATETIME,
  ended_at DATETIME,
  KEY idx_diagnosis (diagnosis_id)
) COMMENT '单类胁迫事件明细';

DROP TABLE IF EXISTS t_stress_prescription;
CREATE TABLE t_stress_prescription (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  diagnosis_id BIGINT NOT NULL,
  parcel_id BIGINT NOT NULL,
  stress_type VARCHAR(24) NOT NULL,
  stress_level VARCHAR(16) NOT NULL,
  title VARCHAR(120) NOT NULL,
  actions_json TEXT COMMENT '分级农事处置动作',
  urgency VARCHAR(16) DEFAULT 'NORMAL' COMMENT 'IMMEDIATE/TODAY/NORMAL',
  status VARCHAR(16) DEFAULT 'PENDING' COMMENT 'PENDING/DISPATCHED/ACKED',
  assigned_to BIGINT COMMENT '下发给农户的 agri-user 用户ID',
  dispatch_note VARCHAR(255),
  dispatched_at DATETIME,
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_parcel (parcel_id, status)
) COMMENT '农事干预处方';

DROP TABLE IF EXISTS t_event_consume_log;
CREATE TABLE t_event_consume_log (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  event_id VARCHAR(64) NOT NULL,
  event_type VARCHAR(64),
  consumer VARCHAR(64),
  payload_hash VARCHAR(64),
  trace_id VARCHAR(64),
  status VARCHAR(16) DEFAULT 'DONE',
  consume_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_event_consumer (event_id, consumer)
) COMMENT '事件消费幂等表';

-- ---------------------------------------------------------------
-- 2. agri-env-forecast：温室环境推演与调控预案域
-- ---------------------------------------------------------------
CREATE DATABASE IF NOT EXISTS agri_env_forecast DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE agri_env_forecast;

DROP TABLE IF EXISTS t_forecast_task;
CREATE TABLE t_forecast_task (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  task_no VARCHAR(40) NOT NULL COMMENT '推演任务编号',
  parcel_id BIGINT NOT NULL,
  horizon_hours INT NOT NULL DEFAULT 24 COMMENT '6/12/24',
  scenario VARCHAR(24) DEFAULT 'NORMAL' COMMENT 'NORMAL/CONSERVATIVE/ENERGY_SAVING',
  status VARCHAR(16) NOT NULL DEFAULT 'QUEUED' COMMENT 'QUEUED/RUNNING/DONE/FAILED',
  progress INT DEFAULT 0,
  confidence_level VARCHAR(16) COMMENT 'HIGH/MEDIUM/REFERENCE',
  degrade_mode TINYINT DEFAULT 0 COMMENT '1-气象源中断，仅本地趋势外推',
  result_json MEDIUMTEXT COMMENT '推演结果（曲线/预胁迫窗口/预案摘要）',
  error_msg VARCHAR(255),
  queued_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  started_at DATETIME,
  finished_at DATETIME,
  UNIQUE KEY uk_task_no (task_no),
  KEY idx_parcel (parcel_id, id)
) COMMENT '推演任务（状态持久化，异步排队执行）';

DROP TABLE IF EXISTS t_forecast_series;
CREATE TABLE t_forecast_series (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  task_id BIGINT NOT NULL,
  metric_code VARCHAR(30) NOT NULL,
  forecast_time DATETIME NOT NULL,
  value DECIMAL(12,2) NOT NULL,
  lower_bound DECIMAL(12,2),
  upper_bound DECIMAL(12,2),
  confidence VARCHAR(16),
  source VARCHAR(24) DEFAULT 'LOCAL_TREND' COMMENT 'LOCAL_TREND/WEATHER_API/DIURNAL',
  KEY idx_task_metric (task_id, metric_code, forecast_time)
) COMMENT '逐点推演序列';

DROP TABLE IF EXISTS t_stress_precheck;
CREATE TABLE t_stress_precheck (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  task_id BIGINT NOT NULL,
  stress_type VARCHAR(24) NOT NULL,
  stress_level VARCHAR(16) NOT NULL,
  probability DECIMAL(5,2),
  window_start DATETIME,
  window_end DATETIME,
  root_cause VARCHAR(24),
  KEY idx_task (task_id)
) COMMENT '预胁迫推演窗口（由 agri-stress 返回）';

DROP TABLE IF EXISTS t_forecast_plan;
CREATE TABLE t_forecast_plan (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  task_id BIGINT NOT NULL,
  parcel_id BIGINT NOT NULL,
  plan_type VARCHAR(24) NOT NULL COMMENT 'CONSERVATIVE/ENERGY_SAVING/CROP_FIRST',
  title VARCHAR(120) NOT NULL,
  risk_level VARCHAR(16),
  actions_json TEXT COMMENT '设备调控动作',
  expected_effect VARCHAR(255),
  status VARCHAR(16) DEFAULT 'DRAFT' COMMENT 'DRAFT/PREVIEWED/APPLIED',
  applied_at DATETIME,
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_task (task_id)
) COMMENT '调控预案';

DROP TABLE IF EXISTS t_event_consume_log;
CREATE TABLE t_event_consume_log (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  event_id VARCHAR(64) NOT NULL,
  event_type VARCHAR(64),
  consumer VARCHAR(64),
  payload_hash VARCHAR(64),
  trace_id VARCHAR(64),
  status VARCHAR(16) DEFAULT 'DONE',
  consume_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_event_consumer (event_id, consumer)
) COMMENT '事件消费幂等表';

-- ---------------------------------------------------------------
-- 3. agri_resource：胁迫事件快照回写绑定（绑定原始时序主键）
-- ---------------------------------------------------------------
USE agri_resource;

DROP TABLE IF EXISTS t_stress_binding;
CREATE TABLE t_stress_binding (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  parcel_id BIGINT NOT NULL,
  diagnosis_no VARCHAR(40) NOT NULL,
  source_service VARCHAR(40) DEFAULT 'agri-stress',
  stress_level VARCHAR(16),
  window_start DATETIME,
  window_end DATETIME,
  metric_id_start BIGINT COMMENT '绑定时序起始主键',
  metric_id_end BIGINT COMMENT '绑定时序结束主键',
  sample_count INT DEFAULT 0,
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_diagnosis_no (diagnosis_no),
  KEY idx_parcel (parcel_id)
) COMMENT '胁迫事件快照回写绑定';

-- ---------------------------------------------------------------
-- 4. agri_user：农事处置任务（接收胁迫处方下发）
-- ---------------------------------------------------------------
USE agri_user;

DROP TABLE IF EXISTS t_farm_task;
CREATE TABLE t_farm_task (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT COMMENT '指派农户',
  farm_id BIGINT COMMENT '地块',
  source_service VARCHAR(40) DEFAULT 'agri-stress',
  source_no VARCHAR(40) COMMENT '来源编号（诊断编号/推演任务编号）',
  title VARCHAR(120) NOT NULL,
  content VARCHAR(500),
  urgency VARCHAR(16) DEFAULT 'NORMAL' COMMENT 'IMMEDIATE/TODAY/NORMAL',
  status TINYINT DEFAULT 0 COMMENT '0-待处理 1-已完成',
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  finish_time DATETIME,
  KEY idx_user_status (user_id, status)
) COMMENT '农事处置任务表';
