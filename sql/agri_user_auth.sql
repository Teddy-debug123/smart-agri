-- 智慧农业 · agri-user 账号体系扩展
-- 1) 用户主表补充昵称 / 头像 / 状态 / 更新时间
-- 2) 第三方绑定关联表 t_user_oauth（QQ / 微信 openid）
-- 3) 刷新令牌会话表 t_user_session（令牌轮换 + 单点退出）
USE agri_user;

ALTER TABLE t_user
  ADD COLUMN nickname VARCHAR(50) NULL COMMENT '昵称/三方昵称' AFTER password,
  ADD COLUMN avatar VARCHAR(255) NULL COMMENT '头像地址' AFTER nickname,
  ADD COLUMN status TINYINT NOT NULL DEFAULT 1 COMMENT '1-正常 0-禁用' AFTER role,
  ADD COLUMN update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP AFTER create_time;

UPDATE t_user SET nickname = COALESCE(real_name, username) WHERE nickname IS NULL;

CREATE TABLE IF NOT EXISTS t_user_oauth (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL COMMENT '主账号ID',
  provider VARCHAR(16) NOT NULL COMMENT 'QQ / WECHAT',
  open_id VARCHAR(128) NOT NULL COMMENT '第三方 openid',
  union_id VARCHAR(128) NULL COMMENT '微信 unionid',
  nickname VARCHAR(64) NULL,
  avatar VARCHAR(255) NULL,
  bind_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_provider_openid (provider, open_id),
  KEY idx_user (user_id)
) COMMENT '第三方账号绑定关联表';

CREATE TABLE IF NOT EXISTS t_user_session (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  access_jti VARCHAR(64) NOT NULL,
  refresh_jti VARCHAR(64) NOT NULL,
  expires_at DATETIME NOT NULL,
  revoked TINYINT NOT NULL DEFAULT 0 COMMENT '0-有效 1-已撤销',
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_refresh_jti (refresh_jti),
  KEY idx_access_jti (access_jti),
  KEY idx_user_revoked (user_id, revoked)
) COMMENT '登录会话与刷新令牌';
