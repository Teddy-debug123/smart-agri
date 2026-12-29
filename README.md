# 智慧农业系统（smart-agri）

基于 Spring Cloud 微服务架构的智慧农业管理系统，共 **7 个业务微服务 + 1 个网关**（agri-gateway，统一入口 8080）。
覆盖农户与地块管理、种植批次、物联网设备接入、农业资源台账与环境指标、适宜性评估与种植辅助决策、阈值告警、农产品销售全链路。
农业数字底座（DDD 重构：`agri-resource` + `agri-suitability`）设计文档见 [docs/agri-digital-foundation-design.md](docs/agri-digital-foundation-design.md)。

## 〇、快速开始（组员克隆后）

```bash
git clone https://github.com/Teddy-debug123/smart-agri.git
cd smart-agri
```

环境要求：**JDK 11**、Maven 3.9+、MySQL 8、Nacos 2.2.x（standalone）、Node 18+（仅前端）。

仓库只提交源码，**不含** `target/`、`node_modules/`、`dist/`、`logs/` 和本地 `.env`，克隆后需要自己打包、装依赖。

第一次跑起来要改三处（都是自己机器的值）：

1. 建库导数据：用 MySQL 依次执行 `sql/smart_agri.sql`（6 个基线库 + 演示数据）→ `sql/agri_resource_suitability.sql`（agri_resource / agri_suitability）→ `sql/agri_stress_forecast.sql`（agri_stress / agri_env_forecast）→ `sql/agri_user_auth.sql`（账号体系扩展表）。前三个脚本自带 `CREATE DATABASE`，不用手工建库。
2. 后端连接：改每个服务 `src/main/resources/application.yml` 里的 `spring.datasource.url/username/password` 和 `spring.cloud.nacos.discovery.server-addr`。**当前仓库里已统一指向组内虚拟机 `192.168.228.128`（Nacos 8848、MySQL 3306，MySQL 密码 `123`）**，换自己机器就按第 2 条改回去。
3. 前端接口地址：把 `web-vue/.env.example` 复制成 `web-vue/.env.development.local`，把 `VITE_API_BASE` 改成你的网关地址（如 `http://127.0.0.1:8080`）。

启动：`mvn -DskipTests clean package` → Windows 用 `scripts/start-all.ps1`，Linux 用 `DB_PWD=你的密码 bash scripts/start-all.sh`；前端 `cd web-vue && npm install && npm run dev`，浏览器打开 http://localhost:5173，账号 `farmer01 / 123456`。

协作方式：不要直接推 main。`git checkout -b feat/你的功能` → 改完 `git add -A && git commit -m "..."` → `git push -u origin feat/你的功能` → 在 GitHub 上开 Pull Request。

## 一、技术栈

| 分类 | 选型 |
| --- | --- |
| 语言 / JDK | Java 11（E:\jdk11） |
| 框架 | Spring Boot 2.7.12 |
| 微服务 | Spring Cloud 2021.0.3、Spring Cloud Alibaba 2021.0.4.0 |
| 注册中心 | Nacos 2.2.3（standalone，127.0.0.1:8848） |
| 远程调用 | OpenFeign + Spring Cloud LoadBalancer |
| 持久层 | MyBatis-Plus 3.4.3 + MySQL 8.0.28 |
| 工具 | Hutool 5.8.11（JWT、MD5、雪花 ID）、Lombok |
| 构建 | Maven 3.9.15 |

## 二、整体架构

```
                          ┌─────────────────────────────┐
                          │  Vue3 控制台 :9090 (web-vue)│
                          └──────────────┬──────────────┘
                                         │ 只访问 8080
                          ┌──────────────▼──────────────┐
                          │      agri-gateway  :8080     │
                          │ 路由转发 · 统一跨域 · 响应头去重 │
                          └──────────────┬──────────────┘
        ┌───────────────┬───────────────┼────────────┬───────────────┬──────────────┐
        ▼               ▼               ▼            ▼               ▼              ▼
   agri-user      agri-farm      agri-device   agri-data      agri-alert    agri-market
     :8081          :8082           :8083        :8084           :8085         :8086
        │               │              ▲            │               │              │
        │               │              └────────────┘ data→device 校验/心跳         │
        │               │                           │               │              │
        │               │                           └───────────────┤ alert→data 巡检
        │               │                                           │              │
        │               └───────────────────────────────────────────┼──────────────┘ market→farm
        └───────────────────────────────────────────────────────────┘ market→user
                          ┌──────────────────────┐
                          │   Nacos 注册中心 8848 │
                          └──────────────────────┘
```

- **网关**：Spring Cloud Gateway，按路径前缀路由（`lb://服务名` 负载均衡），跨域集中处理，并对下游返回的 CORS 头做去重（`DedupeResponseHeader`）。
- **业务服务**：6 个 Servlet 微服务，各自独立数据库，服务间通过 OpenFeign + Nacos 发现互相调用。
- **前端**：控制台只配置一个网关地址，业务服务端口仍可直连用于调试。

## 三、服务清单

| 服务 | 端口 | 数据库 | 职责 | 下游调用 |
| --- | --- | --- | --- | --- |
| agri-gateway | 8080 | — | 统一入口、路由转发、跨域、CORS 头去重 | 按 lb 转发 7 个业务服务 |
| agri-user | 8081 | agri_user | 农户/管理员登录、注册、JWT 签发、用户信息 | — |
| agri-farm | 8082 | agri_farm | 地块/大棚、作物、种植批次 | — |
| agri-device | 8083 | agri_device | 设备注册、状态、心跳、在线统计 | — |
| agri-resource | 8084 | agri_resource | 农业资源主服务：地块台账、土壤/气象/环境指标、校验统计、快照归档审计、领域事件 | agri-device（校验设备 + 心跳，可降级）、MQ |
| agri-alert | 8085 | agri_alert | 阈值规则、告警记录、规则巡检、处理闭环 | agri-resource（/data/latest 兼容）、agri-device（设备信息） |
| agri-market | 8086 | agri_market | 农产品上架、下单扣库存、订单、销售统计 | agri-farm（地块/批次）、agri-user（买家） |
| agri-suitability | 8087 | agri_suitability | 农业适宜性评估：作物评分、种植区划、风险预警，事件驱动自动重算并回写绑定 | agri-resource（基线/绑定）、MQ |

## 四、网关路由规则

| 匹配路径 | 目标服务 |
| --- | --- |
| `/users/**` | agri-user |
| `/farms/**`、`/batches/**` | agri-farm |
| `/devices/**` | agri-device |
| `/data/**`、`/api/v1/parcels/**`、`/api/v1/soil-profiles/**`、`/api/v1/weather-observations/**`、`/api/v1/env-metrics/**`、`/api/v1/metric-definitions/**` | agri-resource |
| `/alerts/**` | agri-alert |
| `/products/**`、`/orders/**`、`/market/**` | agri-market |
| `/api/v1/suitability/**` | agri-suitability |

网关不改写路径（无需 StripPrefix），因此**同一套接口既可通过 `http://127.0.0.1:8080` 访问，也可直连对应服务端口**，便于排查问题。

## 五、目录结构

```
smart-agri
├── pom.xml                     父工程（版本统一、公共依赖）
├── agri-common                 公共模块：R 统一返回、全局异常、JWT、UserContext、CORS、MP 分页
├── agri-gateway                网关 8080（WebFlux，不依赖 agri-common）
├── agri-user                   用户服务 8081
├── agri-farm                   农场服务 8082
├── agri-device                 设备服务 8083
├── agri-contracts              统一契约模块（DTO/事件/错误码/分页/Proto/JSON Schema）
├── agri-resource               农业资源主服务 8084（原 agri-data 重构）
├── agri-alert                  告警服务 8085
├── agri-market                 商城服务 8086
├── agri-suitability            农业适宜性评估服务 8087
├── sql/smart_agri.sql          建库建表 + 演示数据（含 504 条采集数据）
├── sql/agri_resource_suitability.sql  农业数字底座两库建表 + 基线迁移脚本
├── docs/agri-digital-foundation-design.md  领域模型/依赖图/事件流/表设计/接口清单
├── web-vue/                    Vue3 前端工程（视图/组件/接口分层，Vite 开发）
│   ├── src/                    页面与组件源码
│   ├── dist/                   打包产物（9090 静态托管用）
│   └── screenshots/            界面截图
├── scripts/start-all.ps1       一键启动 8 个服务（含网关）
├── scripts/stop-all.ps1        一键停止 8 个服务
├── scripts/start-web.ps1       启动控制台静态页（web-vue/dist → :9090）
└── logs/                       运行日志
```

## 六、启动步骤

1. **MySQL**（服务名 MySQL，root/123456）已启动，首次依次执行基础建库脚本与农业数字底座脚本（后者保留原 `agri_data` 基线并迁移到 `agri_resource`）：

```powershell
& "D:\MySQL\mysql-8.0.28-winx64\bin\mysql.exe" -uroot -p123456 --default-character-set=utf8mb4 -e "source D:/SpringCloud/smart-agri/sql/smart_agri.sql"
& "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -uroot -p123456 --default-character-set=utf8mb4 -e "source D:/桌面/CODE/smart-agri/smart-agri/sql/agri_resource_suitability.sql"
```

> 农业数字底座依赖 **RabbitMQ**（127.0.0.1:5672，guest/guest），Windows 可执行 `D:\rabbitmq\rabbitmq_server-3.12.14\sbin\rabbitmq-service.bat install` 后 `net start RabbitMQ`。

2. **Nacos**（首次或重启后）：

```powershell
$env:JAVA_HOME="E:\jdk11"
C:\Temp\nacos_pkg\nacos\bin\startup.cmd -m standalone
```

3. **编译打包**（`$env:JAVA_HOME` 指向 E:\jdk11）：

```powershell
cd D:\SpringCloud\smart-agri
mvn -DskipTests clean package
```

> 打包前请先停止正在运行的服务，否则 Windows 会锁住 jar 导致 repackage 失败。

4. **启动网关 + 7 个业务服务**（脚本按 8080→8087 顺序拉起，含 agri-resource/agri-suitability）：

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\start-all.ps1
```

5. **启动控制台**（两种方式任选）：

```powershell
# 方式 A：VSCode + Vue3 工程（开发时用，热更新）
#   用 VSCode 打开 D:\SpringCloud\smart-agri\web-vue，终端执行
npm install     # 第一次
npm run dev     # 浏览器打开 http://localhost:5173

# 方式 B：静态托管打包产物（等价于虚拟机 9090 的跑法）
cd D:\SpringCloud\smart-agri\web-vue
npm run build                      # 产物 dist\
powershell -ExecutionPolicy Bypass -File ..\scripts\start-web.ps1
# 浏览器访问 http://127.0.0.1:9090
```

> 前端接口地址在 `web-vue\src\config.js`（唯一配置点）：开发服务器默认连虚拟机网关，
> 打包后自动用当前访问主机 + 8080。工程结构与说明见 `web-vue\README.md`。

6. **停止**：`.\scripts\stop-all.ps1`（Nacos 用 `shutdown.cmd` 关闭）

也可单独启动某个服务：

```powershell
E:\jdk11\bin\java.exe -jar agri-data\target\agri-data-1.0.0.jar
```

## 七、演示账号

| 账号 | 密码 | 角色 | 农场 |
| --- | --- | --- | --- |
| farmer01 | 123456 | 农户 | 青岛绿野家庭农场（张建国） |
| farmer02 | 123456 | 农户 | 即墨蔬菜种植基地（李秀兰） |
| farmer03 | 123456 | 农户 | 平度智慧果园（王海涛） |
| admin | 123456 | 管理员 | 平台运营部 |

登录后返回 JWT，后续请求带 `Authorization: Bearer <token>`，公共模块拦截器解析并放入 `UserContext`（未登录也不拦截，便于演示查询）。

## 八、接口清单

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

### agri-data（:8084）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | /data/report | 上报采集数据（Feign 校验设备并刷新心跳） |
| GET | /data?farmId=&metric=&limit= | 历史数据 |
| GET | /data/latest?farmId= | 各指标最新值 |
| GET | /data/stats/daily?farmId=&metric=&days=7 | 日均曲线 |
| GET | /data/stats/summary?farmId= | 指标均值/极值统计 |

### agri-alert（:8085）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | /alerts/rules?farmId= | 阈值规则 |
| POST | /alerts/rules | 新增规则 |
| GET | /alerts/records?farmId=&status= | 告警记录 |
| POST | /alerts/records/{id}/handle?handler= | 处理告警 |
| POST | /alerts/check?farmId= | 规则巡检（Feign 拉最新数据比对，30 分钟内同规则去重） |

### agri-market（:8086）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | /products?farmId=&name= | 在售农产品 |
| POST | /products | 上架（Feign 校验地块） |
| POST | /orders | 立即下单（幂等、原子扣库存、Feign 查买家） |
| GET | /orders?buyerId= | 订单列表 |
| POST | /orders/pay?buyerId= | 订单付款，body `{orderIds:[...]}`，只把「待付款」改成「已付款」，已付款的自动跳过 |
| PUT | /orders/{id}/status?status= | 订单状态流转 |
| GET | /market/summary | 订单数、销售额、热销商品 |
| POST | /cart/items | 加入购物车 `{productId, quantity, buyerId}`，同商品重复加购累加 |
| GET | /cart?buyerId= | 购物车列表（带单价、库存、小计、合计） |
| PUT | /cart/items/{id}?quantity= | 改数量，`quantity<=0` 等于删除 |
| DELETE | /cart/items/{id} | 删除一行 |
| DELETE | /cart | 清空购物车 |
| POST | /cart/checkout?buyerId= | 购物车结算（幂等），一件商品一条订单；body `{itemIds:[...]}` 只结算勾选条目（不传=整车），成功后只删已结算的行 |

### 下单幂等怎么做的

没有引入 Redis，只用 MySQL 就能保证「同一个请求只成一单」：

1. `t_order.request_no` 建唯一索引，一个幂等键只可能落一张订单；
2. 下单先查 `request_no`，命中就把原订单直接返回（返回体里 `replayed=true`），不再扣库存；
3. 没命中才插订单；并发两个相同请求同时插，撞唯一索引的一方捕获 `DuplicateKeyException` 后回查并复用原订单；
4. 扣库存用 `UPDATE t_product SET stock=stock-? WHERE id=? AND stock>=?`，扣不动就抛异常回滚整笔事务，不会超卖。

幂等键来源：请求头 `X-Request-Id` 优先，其次 body 里的 `requestNo`（最长 64 位）；
两个都不传时，服务端按「买家 + 商品 + 数量 + 30 秒窗口」自动生成（`auto-<md5>`），前端连点也只会成一单。
购物车结算是批量，键按「批次键#商品id」拆，重复提交整批都会命中原订单。

> 老环境升级：执行 `sql/upgrade_market_cart.sql`（加 `t_order.request_no` 唯一索引 + `t_cart` 表）；
> 全新安装直接用最新 `sql/smart_agri.sql` 即可。

## 九、数据模型

| 库 | 表 | 说明 |
| --- | --- | --- |
| agri_user | t_user | 用户（农户/管理员） |
| agri_farm | t_farm、t_batch | 地块、种植批次 |
| agri_device | t_device | 设备（温湿度/土壤/光照/CO2/pH/灌溉/风机） |
| agri_data | t_sensor_data | 采集数据，按 (farm_id, metric, collect_time) 建索引，含近 7 天 504 条演示数据 |
| agri_alert | t_alert_rule、t_alert_record | 阈值规则、告警记录 |
| agri_market | t_product、t_order、t_cart | 农产品、订单（含幂等键）、购物车 |

## 十、已验证链路

- 7 个服务全部注册到 Nacos，端口 8080–8086 正常监听。
- 网关按路径把 `/users`、`/farms`、`/devices`、`/data`、`/alerts`、`/products` 分别转发到对应服务，`lb://` 负载均衡生效。
- 经网关登录 `farmer01/123456` → 拿到 JWT；带 token 经网关读取地块、设备、最新数据、告警规则全部成功。
- 经网关下单时，agri-market 通过 Feign 取到买家真实姓名、计算金额并扣减库存。
- 经网关上报 33.2℃ 到 3 号地块后，`/alerts/check` 生成「提示告警：温度当前值 33.2，高于上限 30.00」；同一规则 30 分钟内不重复告警。
- 网关跨域正常：简单请求与 OPTIONS 预检均返回 `Access-Control-Allow-Origin: http://127.0.0.1:9090`，且响应头无重复值。
- 控制台 6 个状态灯改为探测网关下的各业务路径，全部为绿。

## 十一、部署到 VMware 虚拟机（Linux）

同一套代码已完整部署到 VMware 上的 CentOS 7 虚拟机，**MySQL、Nacos、7 个服务、控制台全部跑在虚拟机里**。

### 11.1 虚拟机环境

| 项 | 值 |
| --- | --- |
| IP / 账号 | `192.168.228.128`（ens33 上另有主地址 `.134`），`root/123456`（SSH 22） |
| 系统 | CentOS 7 x86_64，7 GB 内存 |
| JDK | `java-11-openjdk` 11.0.23（yum 安装） |
| 容器运行时 | Docker 26.1.4 |
| MySQL | 容器 `mysql`（镜像 `mysql:latest`，**root 密码 123**），映射 3306 |
| Nacos | 容器 `nacos`（`nacos/nacos-server:v2.1.0-slim`，standalone），映射 8848/9848 |
| 部署目录 | `/opt/smart-agri`（7 个 jar、`sql/`、`web/`、`scripts/`、`logs/`） |

> 虚拟机里的 MySQL 密码是 `123`，与 jar 内 yml 默认的 `123456` 不同，因此启动脚本用
> `--spring.datasource.password=123` 覆盖；Nacos 地址用 `--spring.cloud.nacos.discovery.server-addr=192.168.228.128:8848`、
> 注册 IP 用 `--spring.cloud.nacos.discovery.ip=192.168.228.128` 覆盖（ens33 有两块地址，不指定会注册成 .134）。

### 11.2 启动 / 停止

```bash
# 1) 依赖容器（已设为开机启动过，重启虚拟机后先拉起）
docker start mysql nacos && sleep 20

# 2) 首次导入数据（仅第一次需要）
cat /opt/smart-agri/sql/smart_agri.sql | docker exec -i mysql mysql -uroot -p123 --default-character-set=utf8mb4

# 3) 启动网关注册的 7 个服务（按 8080→8086 顺序，单个 JVM 限 320MB 堆）
cd /opt/smart-agri && DB_PWD=123 bash scripts/start-all.sh

# 4) 启动静态控制台（虚拟机自带 python2，SimpleHTTPServer 9090）
bash scripts/start-web.sh

# 5) 停止
cd /opt/smart-agri && bash scripts/stop-all.sh
```

首次启动约 60–100 秒（7 个 JVM 并发启动），脚本会轮询端口最多 180 秒。

### 11.3 访问地址

| 入口 | 地址 |
| --- | --- |
| 可视化控制台 | http://192.168.228.128:9090 |
| 统一网关 | http://192.168.228.128:8080 |
| Nacos 控制台 | http://192.168.228.128:8848/nacos |
| 直连服务 | 8081 user、8082 farm、8083 device、8084 data、8085 alert、8086 market |

> 虚拟机 firewalld 已放行 3306、8848、9848、9849、8080–8086、9090。

### 11.4 虚拟机上的两个 SQL 兼容问题（已修）

虚拟机 MySQL 是较新版本（`26.10`），比本机 8.0.28 严格，data 服务初期两条 SQL 报错，均已改：

1. **`only_full_group_by`**：`selectLatestByFarm` 原写法 `GROUP BY t.metric` 却 select 了 `t.id` 等非聚合列，改为 `NOT EXISTS` 取每个指标最新一条（同时按 `id` 处理同秒并列）。
2. **`MAXVALUE` 是保留字**：`selectSummary` 里 `AS maxValue` 直接语法报错，改为反引号 `` AS `maxValue` ``（`minValue`、`total` 一并加反引号），返回 JSON 字段名保持不变。

### 11.5 虚拟机实测结果

| 验证项 | 结果 |
| --- | --- |
| 7 个服务端口 | 8080–8086 全部 UP |
| Nacos 注册 | agri-gateway/user/farm/device/data/alert/market 共 7 个 |
| 网关登录 | `farmer01/123456` → 200，张建国 / 青岛绿野家庭农场 |
| 地块 / 设备 | 4 块（1号智能温室…）、9 台设备（8 台在线） |
| 最新数据 | 湿度 53.6%、土壤湿度 43.1%、光照 22647lux、温度 36.6℃ |
| 7 日日均 | 8 个点，最新 12-25 = 22.6℃ |
| 指标汇总 | 4 项（avg/min/max/total 全出） |
| 告警 | 上报 36.6℃ 后巡检生成「警告告警：温度当前值 36.6，高于上限 32.00」 |
| 下单（Feign） | AG2136…，金额 4.2，买家张建国，库存扣减正常 |
| 销售汇总 | 6 单 / 414.40 元 / 热销红富士苹果 |
| 跨域 | `Access-Control-Allow-Origin: http://192.168.228.128:9090` |
| 控制台 | http://192.168.228.128:9090 返回 200 |

> 前端也可以在 Windows 的 VSCode 里跑：打开 `D:\SpringCloud\smart-agri\web-vue` → `npm run dev` → http://localhost:5173，
> 接口地址由 `src/config.js` 指向虚拟机网关；`npm run build` 出的 `dist` 覆盖到虚拟机 `/opt/smart-agri/web/`，
> 9090 就从单文件版变成 Vue3 版（hash 路由，静态托管可直接刷新）。

> 本机（Windows）那一套仍在运行，两套互不影响：本机连本机 MySQL 3306 + 本机 Nacos 8848，虚拟机连容器 MySQL/Nacos。
