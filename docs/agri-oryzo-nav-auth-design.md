# Oryzo 悬浮导航 + agri-user 账号体系设计

> 范围：oryzo.ai 极简工艺顶部导航（DawnUI 物理交互）、登录/注册/找回密码、QQ/微信 OAuth2.0、三方绑定、角色权限、环境数据页游客只读。
> 实现：`web-vue/src/components/TopNav.vue`、`AuthPanel.vue`、`UserMenu.vue`、`views/AccountView.vue`、`composables/useAuth.js`；后端 `agri-user`、`agri-gateway`、`agri-stress`、`agri-env-forecast`。

## 1. 视觉规范（高保真 UI 描述）

| 项 | 规范 |
|---|---|
| 排版 | 服务入口全部大写几何无衬线（Avenir Next / Futura / Century Gothic 回退），12px / 500 / 字距 0.1em |
| 品牌 | 左侧「智慧农业系统」+ SMART AGRI CLOUD 小字，陶土橙渐变叶标 |
| 配色 | 深棕近黑 `#100904`、奶油 `#ffedd7`、陶土橙 `#dc5000`；浅色主题自动切换为 `#241407` 文字与米白基底，苔绿仅保留在用户头像渐变与业务状态色 |
| 基底 | 默认完全透明；滚动时 `rgba(16,9,4,0 → 0.68)` + `blur(0 → 18px)`，底部分隔线透明度随滚动出现 |
| 激活态 | 当前模块细虚线奶油色下划线（`border-bottom:1px dashed`），图标变为陶土橙并呼吸一次 |
| 右侧 | 未登录：【登录】描边胶囊 +【注册】陶土橙实心胶囊；已登录：头像 + 用户名 + 农场名胶囊，下方 Elastic 下拉 |
| 克制 | 无厚重色块与投影，仅 1px 虚线/细边、圆角胶囊、毛玻璃层次 |

页面本体（环境数据）保持三合一：天气式实况卡（最醒目）→ 一体化时序画布（核心载体）→ 右侧手势抽屉（详情补充）。导航与页面共享 `--scroll-progress`、弹簧曲线与液态玻璃变量。

## 2. 组件清单

| 组件 | 职责 |
|---|---|
| `TopNav.vue` | 固定导航、8 个大写服务入口、MORE 收纳（总览/资源/适宜性/系统）、滚动毛玻璃、移动端圆点胶囊 MENU + 全屏 Liquid Glass 导航（Rubber-band 拖拽关闭）、TaskIsland 锚点 |
| `AuthPanel.vue` | 登录/注册/找回密码液态玻璃浮面板、QQ/微信入口、微信扫码弹窗（正式 iframe / 演示二维码）、全局 OAuth postMessage 接收 |
| `UserMenu.vue` | 用户胶囊、Elastic 下拉：个人中心/修改密码/绑定·解绑 QQ 与微信（对勾状态）/退出登录 |
| `AccountView.vue` | AGRI-USER 个人中心：资料、三方绑定、修改密码、我的农事任务 |
| `useAuth.js` | 登录态计算、`ensureAuth` 游客拦截、`startOAuth` 三种授权模式、令牌刷新后资料同步 |
| `api/http.js` | 自动携带 JWT，401 时用 refreshToken 单例静默续期并重试一次 |
| `TaskIsland.vue`（复用） | 诊断/推演任务从导航锚点 Morph 展开，运行中脉冲徽章，完成粒子弥散 |

## 3. 交互流程

1. **账号密码登录**：登录胶囊 → 浮面板 → `POST /users/login` → 返回 access(120min)+refresh(7d)+profile → 右上角切换用户胶囊 → `user.login` MQ 广播。
2. **注册**：注册胶囊 → 表单（账号/密码/昵称/农场）→ `POST /users/register` → 自动登录。
3. **找回密码**：登录面板「忘记密码」→ 发送验证码（演示回显）→ 验证码 + 新密码重置 → 返回登录。
4. **QQ 登录**：QQ 按钮 → `GET /users/oauth/QQ/authorize` 取 authorizeUrl+state → 新窗口打开 QQ 授权页 → 回调 `/users/oauth/QQ/callback`(GET) 返回 postMessage 页 → 前端接收后登录；未注册自动建号。
5. **微信登录**：微信按钮 → 扫码弹窗（正式为 `open.weixin.qq.com/connect/qrconnect` iframe）→ 扫码重定向回调 → postMessage 完成登录。
6. **绑定/解绑**：用户菜单或个人中心 → `authorize?bind=true`（state 记录 bindUserId）→ 回调仅写 `t_user_oauth` 并刷新资料；解绑 `DELETE /users/oauth/{provider}`。
7. **退出登录**：撤销会话（refreshToken 立即失效）→ 清理本地态 → `user.logout` 广播。
8. **游客操作拦截**：游客可浏览所有只读页；点击诊断/回溯/推演/预案下发/处方下发 → `ensureAuth` 弹出登录面板并注明原因；直接调接口则被网关 401 拦截。

## 4. 动效触发规则（DawnUI）

| 动效 | 触发时机 |
|---|---|
| Spring smooth 放大 1.03 | 导航标签、胶囊按钮 hover，离开阻尼回位 |
| 虚线下划线舒展 | hover 时 `scaleX(0→1)`，弹簧曲线；激活态常显 |
| Material 滚动毛玻璃 | `--scroll-progress` 驱动 blur/底色/边线连续渐变 |
| Liquid Glass 浮层 | 登录/注册/扫码/移动全屏导航开启时 |
| Interactive Dismiss | 弹窗与抽屉：拖拽位移+透明+模糊，阈值 28% 或速度 0.55px/ms 关闭，否则 bouncy 回弹 |
| Rubber-band | 全屏导航向上拖阻尼、向下拖关闭；下拉菜单 Elastic 过冲 |
| 灵动岛 Morph | `runDiagnose` / `createForecast` 创建任务即从导航锚点展开，完成收缩并粒子弥散 |
| SF Symbol 微动画 | 激活导航图标呼吸、主题切换 replace、第三方图标 hover 脉冲 |
| 无障碍 | `prefers-reduced-motion` 或系统设置关闭动效后全部落位，无位移与粒子 |

## 5. 权限模型与拦截逻辑

| 角色 | 能力 |
|---|---|
| 游客 GUEST（无令牌） | 全部 GET 只读：实况、时序、最新诊断、推演结果、告警、商城等 |
| 农户 FARMER（role=1） | 胁迫诊断、回溯复盘、生成推演、预案/处方下发、个人账号管理 |
| 管理员 ADMIN（role=2） | 同农户，预留平台管理扩展 |

三道防线：
1. **前端** `ensureAuth(action)`：游客点击写操作直接弹登录引导，不发请求。
2. **网关** `JwtAuthGatewayFilter`：校验签名+有效期，注入 `X-User-Id/X-User-Role/X-Username/X-Token-Jti`，抹掉客户端伪造头；`/api/v1/stress/**`、`/api/v1/forecast/**` 非 GET 且无有效令牌 → 401 `{code:40100}`。
3. **服务侧** `RoleGuardInterceptor`（stress/forecast）：直连端口的第二道校验；`POST /api/v1/stress/predict` 放行供 forecast 内部预胁迫调用。

## 6. 安全校验规则

- JWT HS256，载荷 `userId/username/role/jti/typ/iat/exp`；access 与 refresh 分型，网关仅接受 `typ=access`。
- 刷新令牌落库 `t_user_session`，**轮换制**：刷新即作废旧会话；退出登录撤销会话，refresh 不可再用。
- OAuth `state` 一次性随机串，10 分钟 TTL、单次消费、provider 匹配校验，防重放/防 CSRF。
- 回调接口独立 `/users/oauth/**`：GET 仅返回 postMessage 页（不输出 HTML 注入内容，JSON 序列化），POST 供前端交换；appId/密钥/回调地址全部在 Nacos，不落代码。
- 密码 MD5 兼容历史数据（建议生产升级 BCrypt）；找回密码不暴露账号是否存在，验证码 10 分钟有效、一次性。
- 登录/注册参数校验：账号 4-32 位白名单字符，密码 ≥6 位，状态禁用账号拒绝登录。
- 生产部署必须改：`JwtUtil.KEY` 外置、找回密码 `expose-code=false` 并接短信通道、配置真实 QQ/微信 appId。

## 7. 数据表（agri_user）

- `t_user`：新增 `nickname/avatar/status/update_time`；`role` 1 农户 2 管理员。
- `t_user_oauth`：`user_id + provider + open_id(+union_id)`，`uk_provider_openid` 唯一，支持一主账号多三方绑定。
- `t_user_session`：`access_jti/refresh_jti/expires_at/revoked`，支撑轮换与单点退出。
- 迁移脚本：`sql/agri_user_auth.sql`（已执行）。

## 8. 事件协议（RabbitMQ topic `agri.domain.exchange`）

| 路由键 | 时机 | 载荷 |
|---|---|---|
| `user.login` | 密码/三方登录、注册自动登录 | `{userId,username,role,channel}` |
| `user.logout` | 单点退出 | `{userId,reason}` |
| `user.oauth.bound` | 绑定/解绑 | `{userId,provider,action}` |

下游 agri-data / agri-stress / agri-env-forecast / agri-alert 按需声明队列绑定上述路由键即可订阅登录态变更；接口级权限实时判定以网关注入的身份头为准，事件用于缓存/会话失效等扩展。

## 9. Nacos 配置（`agri-user.yaml`）

```yaml
agri:
  user:
    jwt: { access-minutes: 120, refresh-days: 7 }
    reset: { expose-code: true, expire-minutes: 10 }   # 生产 expose-code: false
    oauth:
      qq: { app-id: "", app-key: "", redirect-uri: http://127.0.0.1:8081/users/oauth/qq/callback }
      wechat: { app-id: "", app-secret: "", redirect-uri: http://127.0.0.1:8081/users/oauth/wechat/callback,
                qr-connect-url: https://open.weixin.qq.com/connect/qrconnect }
```

**演示授权模式**：appId 为空时 `providers.mode=SIMULATED`——登录走共享演示三方账号并自动注册；绑定按主账号生成隔离模拟 openid（`SIM_QQ_U{userId}`），避免账号间冲突。配置真实 appId 后同一套代码自动切换为 QQ 跳转授权与微信扫码正式链路。

## 10. OpenAPI

见 `docs/openapi/agri-user-auth.openapi.json`（OpenAPI 3.0，覆盖注册/登录/刷新/退出/资料/密码/找回/OAuth/绑定/农事任务）。
