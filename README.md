# 智慧农业系统 · smart-agri

![Java](https://img.shields.io/badge/Java-11-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-2.7.12-6DB33F)
![Spring Cloud](https://img.shields.io/badge/Spring%20Cloud-2021.0.3-6DB33F)
![Nacos](https://img.shields.io/badge/Nacos-2.2.3-1E9BD7)
![Vue](https://img.shields.io/badge/Vue-3-42B883)
![MySQL](https://img.shields.io/badge/MySQL-8.0-4479A1)
![Services](https://img.shields.io/badge/microservices-11-brightgreen)

基于 **Spring Cloud 2021 + Vue3** 的智慧农业 SaaS 数字底座，**11 个业务微服务 + 1 个网关**（统一入口 `:8080`）。
覆盖农户与地块管理、设备接入、农业资源台账与环境时序、适宜性评估、累积胁迫诊断、环境推演、区域气象中台、阈值告警与农产品销售全链路，
同时支持**温室**与**露天大田**两种模式。

> 领域设计文档：[docs/agri-digital-foundation-design.md](docs/agri-digital-foundation-design.md)

## 目录

- [一、快速开始](#一快速开始)
- [二、技术栈](#二技术栈)
- [三、整体架构](#三整体架构)
- [四、服务清单](#四服务清单)
- [五、网关路由](#五网关路由)
- [六、目录结构](#六目录结构)
- [七、核心能力](#七核心能力)
- [八、前端页面](#八前端页面)
- [九、接口清单](#九接口清单)
- [十、演示账号](#十演示账号)
- [十一、数据模型](#十一数据模型)
- [十二、已验证链路](#十二已验证链路)
- [十三、部署到虚拟机（Linux）](#十三部署到虚拟机和linux)
- [十四、已知取舍](#十四已知取舍)

## 一、快速开始

```bash
git clone https://github.com/Teddy-debug123/smart-agri.git
cd smart-agri
```

环境要求：**JDK 11**、**Maven 3.6+**、**MySQL 8**、**Nacos 2.2.x（standalone）**、**Node 18+**（仅前端）。

仓库只提交源码，**不含** `target/`、`node_modules/`、`dist/`、`logs/` 与本地 `.env`，克隆后需要自己打包、装依赖。

第一次跑起来要改三处（都是自己机器的值）：

1. **建库导数据**：用 MySQL 依次执行
   `sql/smart_agri.sql`（6 个基线库 + 演示数据）→ `sql/agri_resource_suitability.sql`（资源/评估两库）→
   `sql/agri_stress_forecast.sql`（胁迫/推演两库）→ `sql/agri_user_auth.sql`（账号体系扩展表）。
   前三个脚本自带 `CREATE DATABASE`，不用手工建库。
2. **后端连接**：改各服务 `src/main/resources/application.yml` 里的
   `spring.datasource.url / username / password` 与 `spring.cloud.nacos.discovery.server-addr`。
   **当前仓库默认指向本机**：Nacos `127.0.0.1:8848`、MySQL `127.0.0.1:3306`、密码 `123456`。
3. **前端接口地址**：把 `web-vue/.env.example` 复制成 `web-vue/.env.development.local`，
   `VITE_API_BASE` 改成你的网关地址（默认 `http://127.0.0.1:8080`）。

启动：

```powershell
# 后端：打包前先停掉正在运行的服务，Windows 会锁 jar
mvn -DskipTests clean package
powershell -ExecutionPolicy Bypass -File .\scripts\start-all.ps1      # 按 8080→8090 顺序拉起

# 前端
cd web-vue
npm install
npm run dev        # http://localhost:5173
# 或 npm run build 后用静态托管 dist（:9090）
```

账号 `farmer01 / 123456`。

协作方式：不要直接推 main。`git checkout -b feat/你的功能` → 改完提交 → `git push -u origin feat/你的功能` → 提 Pull Request。

## 二、技术栈

| 分类 | 选型 |
| --- | --- |
| 语言 / JDK | Java 11 |
| 框架 | Spring Boot 2.7.12 |
| 微服务 | Spring Cloud 2021.0.3、Spring Cloud Alibaba 2021.0.4.0 |
| 注册配置 | Nacos 2.2.3（standalone，127.0.0.1:8848） |
| 远程调用 | OpenFeign + Spring Cloud LoadBalancer |
| 持久层 | MyBatis-Plus 3.4.3 + MySQL 8.0 |
| 工具 | Hutool 5.8.11（JWT、MD5、雪花 ID）、Lombok、springdoc-openapi |
| 构建 | Maven 3.6+、Vite + Vue3 |

## 三、整体架构

```
                       ┌──────────────────────────────┐
                       │  Vue3 控制台 :9090 (web-vue) │
                       └───────────────┬──────────────┘
                                       │ 只访问 8080
                       ┌───────────────▼──────────────┐
                       │       agri-gateway :8080     │
                       │ 路由转发 · 统一跨域 · 头去重 │
                       └───────────────┬──────────────┘
   ┌──────────┬──────────┬────────────┼────────────┬──────────┬──────────┐
   ▼          ▼          ▼            ▼            ▼          ▼          ▼
agri-user  agri-farm  agri-device  agri-resource agri-alert agri-market agri-suitability
  :8081      :8082      :8083        :8084        :8085      :8086        :8087
   │          │          │             │            │          │            │
   └──────────┴──────────┴─────────────┴────────────┴──────────┴────────────┘
                                       │
   ┌───────────────────────────────────┼───────────────────────────────────┐
   ▼                                   ▼                                   ▼
agri-stress :8088          agri-env-forecast :8089              agri-meteo :8090
累积胁迫诊断/处方下发        环境推演/预胁迫窗口/三套预案          区域气象中台/边界修正
   │                                   │                                   │
   └─────────────── 推演边界（室外气象）──────────────────────────────────┘
                       ┌──────────────────────┐
                       │   Nacos 注册中心 8848 │
                       └──────────────────────┘
```

- **网关**：Spring Cloud Gateway，按路径前缀路由（`lb://服务名`），跨域集中处理并对下游 CORS 头去重。
- **业务服务**：各自独立数据库，通过 OpenFeign + Nacos 发现互相调用；气象与推演类服务不依赖数据库，纯计算。
- **前端**：只配置一个网关地址；页面按「监测与分析 / 资源与评估 / 经营与系统」分组。

## 四、服务清单

| 服务 | 端口 | 数据库 | 职责 |
| --- | --- | --- | --- |
| agri-gateway | 8080 | — | 统一入口、路由转发、跨域、CORS 头去重 |
| agri-user | 8081 | agri_user | 登录/注册、JWT 签发、用户与角色 |
| agri-farm | 8082 | agri_farm | 地块/大棚、作物、种植批次 |
| agri-device | 8083 | agri_device | 设备注册、状态、心跳、在线统计 |
| agri-resource | 8084 | agri_resource | 农业资源主服务：地块台账、环境时序（`t_env_metric`）、指标定义、校验统计、快照归档 |
| agri-alert | 8085 | agri_alert | 阈值规则、告警记录、巡检与处理闭环 |
| agri-market | 8086 | agri_market | 农产品上架、购物车、下单扣库存、订单与销售统计 |
| agri-suitability | 8087 | agri_suitability | 适宜性评估：作物评分、种植区划、风险预警，事件驱动重算 |
| agri-stress | 8088 | agri_stress | 累积胁迫诊断引擎：阈值目录、诊断/预演、处方生成与下发 |
| agri-env-forecast | 8089 | agri_env_forecast | 环境推演：6/12/24h 逐点曲线、预胁迫窗口、保守/节能/优先保作物三套预案 |
| agri-meteo | 8090 | — | 区域气象中台：城市/区县解析、实况/历史/预报/7 日、大田样本换算、推演边界修正 |

## 五、网关路由

| 匹配路径 | 目标服务 |
| --- | --- |
| `/users/**` | agri-user |
| `/farms/**`、`/batches/**` | agri-farm |
| `/devices/**` | agri-device |
| `/data/**`、`/api/v1/parcels/**`、`/api/v1/env-metrics/**`、`/api/v1/metric-definitions/**`、`/api/v1/soil-profiles/**`、`/api/v1/weather-observations/**` | agri-resource |
| `/alerts/**` | agri-alert |
| `/products/**`、`/orders/**`、`/cart/**`、`/market/**` | agri-market |
| `/api/v1/suitability/**` | agri-suitability |
| `/api/v1/stress/**` | agri-stress |
| `/api/v1/forecast/**` | agri-env-forecast |
| `/api/v1/meteo/**` | agri-meteo |

网关不改写路径（无需 `StripPrefix`），因此**同一套接口既可通过 `http://127.0.0.1:8080` 访问，也可直连服务端口**，便于排查。

## 六、目录结构

```
smart-agri
├── pom.xml                        父工程（版本统一、公共依赖、模块注册）
├── agri-common                    公共模块：统一返回、全局异常、JWT、UserContext、CORS、MP 分页
├── agri-contracts                 统一契约：DTO / 领域事件 / 错误码 / 分页 / JSON Schema
├── agri-gateway                   网关 8080（WebFlux，不依赖 agri-common）
├── agri-user                      用户服务 8081
├── agri-farm                      农场服务 8082
├── agri-device                    设备服务 8083
├── agri-resource                  农业资源主服务 8084
├── agri-alert                     告警服务 8085
├── agri-market                    商城服务 8086
├── agri-suitability               适宜性评估 8087
├── agri-stress                    累积胁迫诊断 8088
├── agri-env-forecast              环境推演 8089
├── agri-meteo                     区域气象中台 8090
├── sql/                           建库建表 + 演示数据 + 增量升级脚本
├── docs/                          领域模型 / 依赖图 / 事件流 / 表设计
├── web-vue/                       Vue3 前端（视图/组件/接口分层，Vite 构建）
├── scripts/start-all.ps1          一键启动全部后端服务
├── scripts/stop-all.ps1           一键停止
└── logs/                          运行日志（不入库）
```

## 七、核心能力

### 7.1 累积胁迫诊断（agri-stress）

- 阈值目录按「作物 × 生育期」解析，指标超限后按时长与超限幅度累积成指数，而不是单点越界即报；
- 输出胁迫类型（高温 / 干旱 / 强光 / 弱光 / 高湿闷棚）、等级、累积时长、峰值与阈值、根因（自然天气 / 设备未动作 / 叠加）；
- 支持从**真实时序**诊断，也支持 `POST /diagnose/adhoc` 直接投递任意样本序列做沙盒诊断。

### 7.2 环境推演（agri-env-forecast）

- 结合长周期历史时序与外部气象边界，输出未来 6/12/24h 逐点曲线，并送胁迫服务做预胁迫推演；
- 生成**保守 / 节能 / 优先保作物**三套预案，可预览后确认下发；
- 气象源不可用时自动降级为本地趋势外推，并在页面标注「参考性预报」；
- `POST /simulate` 支持任意地区、任意时段的序列直接推演，不落库。

### 7.3 区域气象中台（agri-meteo）

- **天气匹配地区**：内置城市/区县台账（含经纬度与气候区划），支持地名模糊检索与经纬度回填；地块绑定地区后自动拉取该地区气象；
- 逐小时提供气温、湿度、风速风向、云量、降水、紫外线、露点、光照与日照，另附 7 日逐日简卡；
- 每条数据统一标注三档可信度：**权威实况 / 商业预报 / 缓存兜底**，并注明来源；
- `POST /boundary/adjust` 用区域气象修正预胁迫概率，返回修正因子、气象依据与三套预案的气象联动备注；
- 未接入真实气象 API 时使用**内置合成气象源**：按气候区划 + 季节/日变化 + 多日干湿周期 + 平滑确定性扰动生成，
  同一地区同一时刻结果稳定可复现，页面明确标注「合成演示数据」，并预留真实 API 适配位。

### 7.4 绘图颗粒度对齐

- 时序画布双层图层：**室内传感真值（实线） + 室外区域气象（浅灰细虚线）**，预报区间与推演置信带同轴叠加；
- 降雨时段以浅灰半透明色块标记，大风节点挂 `SF` 风标，hover 时室内/室外两组读数联动；
- 保留胁迫色带（干旱橙 / 高温红 / 弱光蓝）与阈值参考线，框选时间区间可触发回溯诊断或查看预胁迫。

## 八、前端页面

| 路由 | 页面 | 归属服务 |
| --- | --- | --- |
| `/` | 登录 / 着陆页 | agri-user |
| `/overview` | 数据总览 | agri-gateway |
| `/resource` | 资源台账 | agri-resource |
| `/suitability` | 适宜性评估 | agri-suitability |
| `/farm` | 农场地块 | agri-farm |
| `/device` | 设备监管 | agri-device |
| `/data` | 环境数据（室内真值 + 室外气象卡片组 + 双层时序） | agri-resource |
| `/meteo` | 区域气象 & 大田胁迫预演 | agri-meteo |
| `/stress` | 胁迫诊断 | agri-stress |
| `/forecast` | 环境推演（边界图层 + 三套预案） | agri-env-forecast |
| `/sandbox` | 沙盒推演（气象驱动 + 手改注入） | agri-env-forecast |
| `/alert` | 告警看板 | agri-alert |
| `/market`、`/cart`、`/orders` | 农品商城 / 购物车 / 我的订单 | agri-market |
| `/system` | 系统管理 | agri-gateway |

前端接口地址唯一配置点是 `web-vue/src/config.js`（读 `VITE_API_BASE`，缺省走当前主机的 8080）。

## 九、接口清单

> 所有接口均可通过网关 `http://127.0.0.1:8080` 访问，路径与下表一致（同时保留各服务端口直连）。

### agri-user（:8081）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | /users/login | 登录，返回 token + 用户 |
| POST | /users/register | 注册（密码 MD5） |
| GET | /users/{id} | 用户详情 |
| GET | /users/list | 用户列表 |
| GET | /users/current | 当前登录用户 |

### agri-farm（:8082）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | /farms?userId= | 地块列表 |
| GET | /farms/{id} | 地块详情 |
| POST | /farms | 新增地块 |
| GET | /farms/{farmId}/batches | 地块下种植批次 |
| GET | /batches/{id} | 批次详情 |
| POST | /batches | 新增批次 |

### agri-device（:8083）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | /devices?farmId=&type= | 设备列表 |
| GET | /devices/{id} | 设备详情 |
| GET | /devices/by-no/{deviceNo} | 按编号查设备 |
| POST | /devices | 注册设备 |
| POST | /devices/{deviceNo}/heartbeat | 设备心跳 |
| PUT | /devices/{id}/status?status= | 在线状态切换 |
| GET | /devices/stats/overview?farmId= | 在线/离线统计 |

### agri-resource（:8084）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | /api/v1/parcels/{id} | 地块台账 |
| GET | /api/v1/parcels/{id}/baseline | 地块环境基线 |
| GET | /api/v1/parcels/{id}/snapshots | 快照归档 |
| GET | /api/v1/env-metrics?parcelId=&hours= | 环境时序（画布数据源） |
| GET | /api/v1/env-metrics/latest?parcelId= | 各指标最新值 |
| GET | /api/v1/env-metrics/stats/daily、/stats/summary | 日均曲线 / 指标汇总 |
| GET | /api/v1/metric-definitions | 指标定义（单位/量纲） |
| GET | /api/v1/soil-profiles/{id} | 土壤剖面 |
| GET | /api/v1/weather-observations | 气象观测 |

### agri-alert（:8085）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | /alerts/rules?farmId= | 阈值规则 |
| POST | /alerts/rules | 新增规则 |
| GET | /alerts/records?farmId=&status= | 告警记录 |
| POST | /alerts/records/{id}/handle?handler= | 处理告警 |
| POST | /alerts/check?farmId= | 规则巡检（30 分钟内同规则去重） |

### agri-market（:8086）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | /products?farmId=&name= | 在售农产品 |
| POST | /products | 上架（Feign 校验地块） |
| POST | /orders | 立即下单（幂等、原子扣库存、Feign 查买家） |
| GET | /orders?buyerId= | 订单列表 |
| POST | /orders/pay?buyerId= | 订单付款，body `{orderIds:[...]}`，只把「待付款」改成「已付款」 |
| PUT | /orders/{id}/status?status= | 订单状态流转 |
| GET | /market/summary | 订单数、销售额、热销商品 |
| POST | /cart/items | 加入购物车 `{productId, quantity, buyerId}`，重复加购累加 |
| GET | /cart?buyerId= | 购物车列表（含单价、库存、小计、合计） |
| PUT | /cart/items/{id}?quantity= | 改数量，`quantity<=0` 等于删除 |
| DELETE | /cart/items/{id} | 删除一行 |
| DELETE | /cart | 清空购物车 |
| POST | /cart/checkout?buyerId= | 购物车结算（幂等），body `{itemIds:[...]}` 只结算勾选条目 |

<details>
<summary>下单幂等是怎么做的（点开）</summary>

没有引入 Redis，只用 MySQL 就能保证「同一个请求只成一单」：

1. `t_order.request_no` 建唯一索引，一个幂等键只可能落一张订单；
2. 下单先查 `request_no`，命中就把原订单直接返回（`replayed=true`），不再扣库存；
3. 没命中才插订单；并发撞唯一索引的一方捕获 `DuplicateKeyException` 后回查并复用原订单；
4. 扣库存用 `UPDATE t_product SET stock=stock-? WHERE id=? AND stock>=?`，扣不动就整笔回滚，不会超卖。

幂等键来源：请求头 `X-Request-Id` 优先，其次 body 的 `requestNo`；都不传时按「买家 + 商品 + 数量 + 30 秒窗口」自动生成。
购物车结算是批量，键按「批次键#商品id」拆，重复提交整批都会命中原订单。

</details>

### agri-suitability（:8087）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | /api/v1/suitability/assessments | 生成适宜性评估 |
| POST | /api/v1/suitability/assessments/batch | 批量评估 |
| GET | /api/v1/suitability/assessments | 评估列表 |
| GET | /api/v1/suitability/assessments/{id} | 评估详情 |
| GET | /api/v1/suitability/parcels/{parcelId}/latest | 地块最近一次评估 |
| GET | /api/v1/suitability/parcels/{parcelId}/zoning | 种植区划建议 |
| GET | /api/v1/suitability/parcels/{parcelId}/risks | 风险预警 |
| GET | /api/v1/suitability/crops | 支持作物目录 |
| GET | /api/v1/suitability/stats/overview | 统计概览 |

### agri-stress（:8088）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | /api/v1/stress/diagnoses | 生成胁迫诊断（基于地块真实时序） |
| GET | /api/v1/stress/diagnoses?parcelId= | 诊断历史 |
| GET | /api/v1/stress/diagnoses/{id} | 诊断详情 |
| GET | /api/v1/stress/parcels/{parcelId}/latest | 最近一次诊断 |
| GET | /api/v1/stress/parcels/{parcelId}/timeline | 胁迫色带时序 |
| GET | /api/v1/stress/parcels/{parcelId}/prescriptions | 农事处方 |
| POST | /api/v1/stress/prescriptions/{id}/dispatch | 处方下发设备 |
| POST | /api/v1/stress/predictions | 预胁迫预判 |
| POST | /api/v1/stress/diagnose/adhoc | **任意样本序列直接诊断**（沙盒 / 大田气象驱动，不落库） |
| GET | /api/v1/stress/tolerances?crop=&stage= | 阈值目录 |
| GET | /api/v1/stress/stats/overview | 统计概览 |

### agri-env-forecast（:8089）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | /api/v1/forecast/tasks | 创建推演任务（6/12/24h） |
| GET | /api/v1/forecast/tasks?parcelId= | 任务列表 |
| GET | /api/v1/forecast/tasks/{id} | 任务详情（含曲线、预胁迫窗口、三套预案） |
| GET | /api/v1/forecast/tasks/{id}/plans | 预案列表 |
| GET | /api/v1/forecast/parcels/{parcelId}/latest | 最近一次推演 |
| POST | /api/v1/forecast/plans/{id}/preview | 预案预览 |
| POST | /api/v1/forecast/plans/{id}/apply | 预案确认下发 |
| POST | /api/v1/forecast/simulate | **任意序列直接推演**（沙盒） |
| GET | /api/v1/forecast/stats/overview | 统计概览 |
| GET | /api/v1/forecast/config | 推演参数与气象源状态 |

### agri-meteo（:8090）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | /api/v1/meteo/resolve?q=&lat=&lon= | 城市/区县模糊检索，经纬度回填 |
| GET | /api/v1/meteo/current?regionCode=&district=&lat=&lon= | 区域实况（权威实况档） |
| GET | /api/v1/meteo/history?hours=48 | 历史气象时序 |
| GET | /api/v1/meteo/forecast?hours=24 | 未来预报（含置信区间，超时效降为缓存兜底档） |
| GET | /api/v1/meteo/daily?days=7 | 7 日逐日简卡 |
| GET | /api/v1/meteo/snapshot?historyHours=48&forecastHours=24&days=7 | 首屏快照（实况+历史+预报+逐日） |
| GET | /api/v1/meteo/field-series?hours=48 | 大田样本：气象换算为四类胁迫指标（墒情为推算值） |
| POST | /api/v1/meteo/boundary/adjust | 推演边界修正：修正预胁迫概率 + 预案气象联动备注 |
| GET | /api/v1/meteo/config | 气象源与可信度说明 |

## 十、演示账号

| 账号 | 密码 | 角色 | 农场 |
| --- | --- | --- | --- |
| farmer01 | 123456 | 农户 | 青岛绿野家庭农场（张建国） |
| farmer02 | 123456 | 农户 | 即墨蔬菜种植基地（李秀兰） |
| farmer03 | 123456 | 农户 | 平度智慧果园（王海涛） |
| admin | 123456 | 管理员 | 平台运营部 |

登录后返回 JWT，后续请求带 `Authorization: Bearer <token>`；未登录也可只读查询，便于演示。

## 十一、数据模型

| 库 | 表 | 说明 |
| --- | --- | --- |
| agri_user | t_user | 用户（农户/管理员） |
| agri_farm | t_farm、t_batch | 地块、种植批次 |
| agri_device | t_device | 设备（温湿度/土壤/光照/CO2/pH/灌溉/风机） |
| agri_resource | t_env_metric 等 | 环境时序（按地块/指标/采集时间索引）、指标定义、地块台账 |
| agri_alert | t_alert_rule、t_alert_record | 阈值规则、告警记录 |
| agri_market | t_product、t_order、t_cart | 农产品、订单（含幂等键）、购物车 |
| agri_stress | 诊断/处方相关表 | 诊断结果、胁迫事件、农事处方 |
| agri_env_forecast | 任务/预案相关表 | 推演任务、逐点曲线、调控预案 |

## 十二、已验证链路

- 11 个服务全部注册到 Nacos，端口 8080–8090 正常监听，前端 9090 正常托管。
- 经网关登录 `farmer01/123456` → 拿 JWT → 读取地块、设备、最新数据、告警规则全部成功。
- 网关按路径把 `/users`、`/farms`、`/devices`、`/api/v1/env-metrics`、`/alerts`、`/products`、`/api/v1/stress`、`/api/v1/forecast`、`/api/v1/meteo` 分发到对应服务。
- 环境数据页：室内 4 项真值卡 + 室外 6 项区域气象卡（带可信度标签），双层时序图例齐全，无报错。
- 区域气象页：`resolve → snapshot → field-series → stress/adhoc → boundary/adjust` 全链路 200，风险列表按权重排序，抽屉详情可退场。
- 环境推演页：三套预案卡片附气象联动备注，预胁迫窗口标注「概率已结合区域气象修正（x×）」。
- 沙盒页：区域气象生成 25 个整点样本，手改单元格标记为「人为注入」，推演与诊断均正常返回。
- 区域气象页「同步至环境推演」一键跳转后自动生成保守/节能/优先保作物三套预案。
- 经网关上报 33.2℃ 后 `/alerts/check` 生成「提示告警：温度当前值 33.2，高于上限 30.00」，同一规则 30 分钟内不重复告警。
- 网关跨域正常：简单请求与 OPTIONS 预检均返回 `Access-Control-Allow-Origin`，响应头无重复值。

## 十三、部署到虚拟机（Linux）

同一套代码也可完整部署到 VMware 上的 CentOS 7 虚拟机（MySQL、Nacos、全部服务、控制台都在虚拟机内）。

| 项 | 值 |
| --- | --- |
| IP / 账号 | `192.168.228.128`，`root/123456`（SSH 22） |
| 系统 | CentOS 7 x86_64 |
| JDK | `java-11-openjdk` 11.0.23 |
| MySQL | 容器 `mysql`（**root 密码 123**），映射 3306 |
| Nacos | 容器 `nacos/nacos-server:v2.1.0-slim`（standalone），映射 8848/9848 |
| 部署目录 | `/opt/smart-agri`（jar、`sql/`、`web/`、`scripts/`、`logs/`） |

```bash
docker start mysql nacos && sleep 20
cat /opt/smart-agri/sql/smart_agri.sql | docker exec -i mysql mysql -uroot -p123 --default-character-set=utf8mb4
cd /opt/smart-agri && DB_PWD=123 bash scripts/start-all.sh     # 可用 --spring.datasource.password 等参数覆盖
bash scripts/start-web.sh                                      # 9090 静态控制台
```

> 虚拟机上 MySQL 密码与 jar 内默认值不同，启动脚本用 `--spring.datasource.password=123`
> 与 `--spring.cloud.nacos.discovery.server-addr=192.168.228.128:8848` 覆盖；注册 IP 需显式指定，否则会注册成网卡第二地址。

**虚拟机上修过的两个 SQL 兼容问题**

1. `only_full_group_by`：`selectLatestByFarm` 原 `GROUP BY t.metric` 却 select 非聚合列，改为 `NOT EXISTS` 取每个指标最新一条；
2. `MAXVALUE` 是保留字：`selectSummary` 中 `AS maxValue` 改为反引号 `` AS `maxValue` ``，返回字段名不变。

## 十四、已知取舍

- **区域气象为合成数据**：未接真实气象 API 前，`agri-meteo` 用算法按地区与时间生成序列，页面均标注「合成演示数据 / 仅作边界参考」，不冒充真实天气；接入真实源只需替换引擎，上层接口与可信度语义不变。
- **大田模式无本地传感器**：`/meteo` 的大田胁迫结果完全由区域气象驱动，土壤墒情采用简化水量平衡推算，页面明确提示「结果仅作参考」。
- **概率修正在边界层完成**：区域气象只修正预胁迫概率与预案备注，不改动推演曲线与预案动作本身，保证原有业务逻辑不被破坏。
- **配置默认本机**：仓库内各服务 `application.yml` 指向 `127.0.0.1`（Nacos 8848 / MySQL 3306，密码 `123456`）；部署到团队虚拟机时请自行改回该机地址。