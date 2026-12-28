# agri-stress × agri-env-forecast 设计与交付说明

> 所属集群：smart-agri 智慧农业微服务集群（现共 10 个可运行服务）
> 新增服务：`agri-stress`（8088，作物环境胁迫诊断）、`agri-env-forecast`（8089，温室环境推演与调控预案）
> 网关：8080 统一入口；前端：9090 静态托管（`web-vue/dist`）

---

## 1. 服务定位与边界

| 服务 | 端口 | 定位 | 数据归属 |
| --- | --- | --- | --- |
| agri-stress | 8088 | 作物环境胁迫诊断：生理累积胁迫模型、五类胁迫、根因溯源、分级处方、脏数据甄别 | `agri_stress` 库 |
| agri-env-forecast | 8089 | 温室环境推演：6/12/24h 逐点曲线、预胁迫窗口、三套预案、异步任务 | `agri_env_forecast` 库 |

上游依赖（只读）：`agri-resource`（时序）、`agri-farm`（地块/作物/生育期）、`agri-device`（执行器状态与调度能力）。
下游协作（写入）：`agri-alert`（专项告警）、`agri-user`（农事任务）、`agri-device`（预案下发）。

---

## 2. DDD 领域分层

```
com.agri.stress
├── interfaces            # REST + DTO + 统一异常
│   ├── rest/StressController
│   ├── dto/{DiagnoseRequest, PredictRequest, DiagnosisVO, TimelineVO, PredictionVO}
│   └── advice/GlobalApiExceptionHandler
├── application           # 用例编排（CQRS 分离）
│   ├── StressCommandService      # 写：诊断、预演、告警、快照回写、事件发布
│   ├── StressQueryService        # 读：分页、详情、画布、统计
│   ├── StressPrescriptionService # 处方生成与下发
│   ├── StressContextService      # 跨服务上下文聚合（防腐层）
│   ├── StressScanJob             # 实时巡检
│   └── StressAssembler           # 领域对象 → 视图对象
├── domain                # 领域模型与领域服务（不依赖持久化）
│   ├── model/{StressDiagnosis, StressEventRecord, StressPrescription, StressType, StressLevel, RootCause}
│   └── service/{AccumulatedStressEngine, ToleranceCatalog, ResolvedTolerance, MetricSample, DeviceSnapshot, StressOutcome}
└── infrastructure
    ├── client（Feign + FallbackFactory）
    ├── config（Nacos 参数、Sentinel、OpenAPI、线程池、TraceId）
    ├── mq（RabbitMQ 拓扑、事件订阅与发布）
    └── persistence/mapper
```

`agri-env-forecast` 同构：`ForecastCommandService`（写）/ `ForecastQueryService`（读）/ `TrendForecastEngine`（领域模型）/ `AdaptationPlanBuilder`（预案）/ `ForecastPlanService`（下发）/ `ForecastScheduledJob`（定时）。

---

## 3. 领域模型

```mermaid
classDiagram
  class StressDiagnosis {
    +String diagnosisNo
    +Long parcelId
    +String cropName
    +String growthStage
    +String mode  // REALTIME/RETRO/PREDICT
    +String stressLevel
    +String dominantType
    +int accumulatedMinutes
    +decimal accumulateIndex
    +boolean instantExceeded
    +String rootCause
    +String dataQuality
    +String summary
  }
  class StressEventRecord {
    +String stressType
    +String stressLevel
    +int accumulatedMinutes
    +decimal peakValue
    +decimal thresholdValue
    +decimal exceedRatio
    +datetime startedAt
    +datetime endedAt
  }
  class StressPrescription {
    +String title
    +String actionsJson
    +String urgency
    +String status
    +Long assignedTo
  }
  StressDiagnosis "1" --> "0..5" StressEventRecord
  StressDiagnosis "1" --> "0..5" StressPrescription

  class ForecastTask {
    +String taskNo
    +int horizonHours
    +String status
    +String confidenceLevel
    +int degradeMode
  }
  class ForecastSeries {
    +String metricCode
    +datetime forecastTime
    +decimal value
    +decimal lowerBound
    +decimal upperBound
    +String confidence
  }
  class StressPrecheck {
    +String stressType
    +String stressLevel
    +decimal probability
    +datetime windowStart
    +datetime windowEnd
  }
  class ForecastPlan {
    +String planType
    +String actionsJson
    +String status
  }
  ForecastTask "1" --> "*" ForecastSeries
  ForecastTask "1" --> "*" StressPrecheck
  ForecastTask "1" --> "3" ForecastPlan
```

---

## 4. 事件驱动与联动链路

```mermaid
sequenceDiagram
  participant D as agri-device
  participant R as agri-resource
  participant RMQ as RabbitMQ
  participant S as agri-stress
  participant F as agri-env-forecast
  participant A as agri-alert
  participant U as agri-user

  D->>R: 心跳/采集上报
  R->>RMQ: resource.env.updated
  RMQ->>S: 消费（幂等 + 地块防抖 60s）
  S->>R: Feign 拉取窗口时序
  S->>D: 读取通风/灌溉/遮阳状态
  S->>A: 中/重度 → 胁迫专项告警
  S->>R: 快照回写（绑定 metric_id 区间）
  S->>RMQ: stress.diagnosed / stress.alerted
  S->>U: 处方下发 → t_farm_task

  F->>R: 读取长周期历史
  F->>F: 趋势 + 日变化 + 气象修正（异步任务）
  F->>S: /stress/predictions（未来序列）
  S-->>F: 预胁迫窗口（类型/等级/概率）
  F->>A: 风险预告
  F->>D: 预案下发（FAN/SHADE/IRRIGATION/LIGHT）
  F->>RMQ: forecast.completed / forecast.plan.applied
```

事件类型（`agri-contracts` 新增）：

| 事件 | 生产者 | 载荷要点 |
| --- | --- | --- |
| `stress.diagnosed` | agri-stress | diagnosisNo、parcelId、stressLevel、dominantType、accumulatedMinutes、rootCause |
| `stress.alerted` | agri-stress | 同上，中/重度时额外发布 |
| `stress.prescription.dispatched` | agri-stress | 处方ID、地块、指派农户 |
| `forecast.completed` | agri-env-forecast | taskNo、parcelId、horizonHours、preStressLevel、riskTypes |
| `forecast.plan.applied` | agri-env-forecast | planId、taskNo、parcelId、planType、actions |

> 消费幂等：`t_event_consume_log(event_id, consumer)` 唯一键 + `INSERT IGNORE`。发布采用标准信封 `DomainEvent` 与持久化消息。

---

## 5. 库表设计

### 5.1 `agri_stress`

| 表 | 说明 | 关键索引 |
| --- | --- | --- |
| `t_stress_diagnosis` | 诊断结论（写模型） | `uk_diagnosis_no`、`idx_parcel_time` |
| `t_stress_event` | 单类胁迫事件 | `idx_diagnosis` |
| `t_stress_prescription` | 分级农事处方 | `idx_parcel(parcel_id, status)` |
| `t_event_consume_log` | 事件幂等 | `uk_event_consumer` |

### 5.2 `agri_env_forecast`

| 表 | 说明 | 关键索引 |
| --- | --- | --- |
| `t_forecast_task` | 任务与状态（QUEUED/RUNNING/DONE/FAILED） | `uk_task_no`、`idx_parcel` |
| `t_forecast_series` | 逐点推演序列（含置信区间） | `idx_task_metric` |
| `t_stress_precheck` | 预胁迫窗口 | `idx_task` |
| `t_forecast_plan` | 三套调控预案 | `idx_task` |
| `t_event_consume_log` | 事件幂等 | `uk_event_consumer` |

### 5.3 既有库最小改动

| 库 | 表 | 用途 |
| --- | --- | --- |
| `agri_resource` | `t_stress_binding` | 胁迫事件快照回写，绑定原始时序主键区间（`uk_diagnosis_no`） |
| `agri_user` | `t_farm_task` | 接收处方/预案下发的农事任务 |

初始化脚本：[agri_stress_forecast.sql](../sql/agri_stress_forecast.sql)

---

## 6. 模型说明

### 6.1 生理累积胁迫模型

1. **窗口与锚点**：以该地块最新采集时刻为锚点向前回溯（默认 6h）；回溯复盘最多 168h。
2. **脏数据甄别**：量程校验 + 相邻跳变比例 > 0.6 判为漂移剔除 + 有效样本 < 3 不参与判定；结果标记 `DRIFT_FILTERED`。
3. **累积计算**：对每类胁迫按相邻样本时间差 `dt`（1~60min 截断）累加：
   - 越界比 `r = (v - threshold) / span`（下限类取反向），`span = 20% 阈值`；
   - 累积指数 `Σ dt × (1 + r)`，累积分钟 `Σ dt`；
   - 等级：`≥ severeMinutes → HIGH`，`≥ warnMinutes → MEDIUM`，`> 0 → LOW`。
4. **瞬时 vs 累积**：`r ≥ 1`（越界超过 20%）标记 `instantExceeded`，与累积伤害分开展示。
5. **根因溯源**：结合执行器在场/在线状态与温室属性：
   - 高温/强光 → 自然天气；若风机/遮阳离线 → 叠加设备因素；
   - 干旱 → 灌溉缺失或离线为设备主因；
   - 高湿闷棚 → 通风/遮阳未动作；
   - 输出 `NATURAL_WEATHER / DEVICE_INACTIVE / MIXED / UNKNOWN`。
6. **分级处方**：按胁迫类型生成 3 条可执行动作，紧急度 `IMMEDIATE / TODAY / NORMAL`。

### 6.2 环境推演模型

1. **基线**：最近 6 个样本均值 + 一阶趋势（限幅 ±15% 振幅）。
2. **日变化**：温度峰值 14:00、湿度反向、光照 6~18 点正弦、土壤水分缓慢衰减并按日补水。
3. **气象修正**：配置外部气象源时按 60% 本地 + 40% 气象融合；不可用则 `degradeMode=1`，仅本地趋势外推。
4. **置信度**：≤6h `HIGH`，≤12h `MEDIUM`，其余 `REFERENCE`；置信区间半宽随步长扩大。
5. **异步排队**：`Semaphore(maxConcurrency)` 限流，任务状态与进度持久化；支持批量地块并行、限流隔离。
6. **预案**：保守 / 节能 / 优先保作物，动作包含设备类型、开关、时间窗与说明；可预览、人工确认后下发。

---

## 7. 接口与错误码

- OpenAPI 3.0：[agri-stress.openapi.json](openapi/agri-stress.openapi.json)、[agri-env-forecast.openapi.json](openapi/agri-env-forecast.openapi.json)
- 在线文档：`http://127.0.0.1:8088/swagger-ui.html`、`http://127.0.0.1:8089/swagger-ui.html`

统一错误码（`ErrorCode`）：

| code | 含义 |
| --- | --- |
| 200 | ok |
| 40000 | 请求参数错误 |
| 40001 | 数据校验失败 |
| 40400 | 资源不存在 |
| 40900 / 40901 | 版本冲突 / 重复事件 |
| 42900 | 请求过于频繁（Sentinel 流控） |
| 50000 | 系统内部错误 |
| 50300 | 依赖服务暂不可用，已执行降级策略 |

---

## 8. 配置中心与降级

Nacos 已发布：

- `agri-stress.yaml`：回溯窗口、防抖、脏数据阈值、巡检地块、Sentinel QPS、五类作物 × 生育期耐受参数。
- `agri-env-forecast.yaml`：历史窗口、步长、并发、定时推演、气象源、置信度分段。

降级矩阵：

| 故障 | 行为 |
| --- | --- |
| agri-resource 不可用 | 诊断为 `DEGRADED`，回退传统阈值告警；推演任务直接失败并记录原因 |
| agri-farm 不可用 | 使用默认作物/生育期参数（通用阈值）继续诊断 |
| agri-device 不可用 | 执行器状态为空，根因标记“待人工核实”；预案下发返回失败可重试 |
| agri-stress 不可用 | 推演照常出曲线，预胁迫窗口缺失，预案退化为基础通风 |
| 外部气象源中断 | `degradeMode=1`，仅本地趋势外推，前端标注“参考性预报” |

---

## 9. 环境数据页面（三合一）交付说明

### 9.1 页面流转

```
环境数据 /data?farmId=
  ├─ 顶部：地块选择 · 时段 24/48/72h · 立即诊断 · 生成推演
  ├─ 实况卡片组（温度/湿度/土壤湿度/光照）
  │    ├─ 点击卡片 → 聚焦对应曲线（平滑滚动 + 画布选中）
  │    └─ 状态标签：适宜 / 预警 / 胁迫（与阈值同源）
  ├─ 时序画布（历史实线 + 当前锚点 + 推演虚线/置信带 + 胁迫色带）
  │    ├─ 悬停 → 最近点读数
  │    ├─ 框选历史区间 → POST /stress/diagnoses (RETRO) → 抽屉切到诊断并展示复盘
  │    ├─ 框选预报区间 → 抽屉切到预报并提示命中的预胁迫窗口
  │    └─ 指标切换 → 曲线、阈值参考线同步刷新
  └─ 右侧抽屉（可收起）
       ├─ 当前胁迫诊断：等级/累积时长/累积指数/根因/数据质量 + 单类事件 + 分级处方（下发农户）
       └─ 未来推演预报：置信度/降级标识 + 预胁迫窗口 + 三套预案（预览 / 确认下发）
```

### 9.2 交互状态

| 状态 | 触发 | 表现 |
| --- | --- | --- |
| 装载 | 切地块/时段 | 画布覆盖轻量加载层与骨架 |
| 诊断中 | 点击立即诊断 | 按钮脉冲 + 禁用，完成后轻提示并刷新色带 |
| 推演中 | 生成推演 | 按钮脉冲，1.5s 轮询，进度到 DONE 自动展开预报页签 |
| 风险提醒 | 预胁迫窗口存在 | 对应实况卡图标呼吸脉冲、页签风险圆点 |
| 下发成功 | 处方/预案下发 | 绿色提示（粒子反馈由全局 ParticleLayer 承担） |
| 降级 | 气象源为空 | 页脚“气象源：本地趋势外推” + 任务卡片“已降级” |

### 9.3 动效触发时机（克制版）

- 卡片入场：`v-spring-reveal` 45ms 递增，仅首屏一次。
- 卡片 hover：上浮 3px + 轻微缩放（弹簧 easing），不改变布局。
- 指标切换/地块切换：曲线路径与阈值线 240ms 过渡。
- 诊断/预报页签：内容淡入 200ms；预案预览展开 240ms。
- 风险状态：图标呼吸 1.6~2.2s 循环，仅在中/重度胁迫或预胁迫窗口出现。
- 已移除：拖拽排序、手势退场、橡皮筋分页、假数据 GIS 地图等低价值交互。

### 9.4 高保真 UI 描述

- **实况卡片**：暗/亮双主题自适应液态玻璃（半透明白/黑渐进叠层 + 背景模糊），左侧 SF Symbol 风格线性图标，右上角状态胶囊；主数值 27px 等宽字体，右上角微型涨跌箭头，卡片内嵌 104×24 sparkline；底部左侧设备号、右侧采集时刻。
- **画布**：1000×330 viewBox，左侧 48px 刻度区；历史主线 1.9px 苔绿，推演 1.8px 虚线蓝 + 12% 透明度置信带；胁迫色带按等级使用琥珀/橙/红 8%~16% 透明；阈值线虚线琥珀并在右端标注阈值；锚点竖虚线标注“当前”；拖动出现 14% 苔绿选框。
- **抽屉**：372px，双页签等宽，诊断区 2×2 指标块 + 事件时间线 + 处方卡；预案卡三种状态（草稿/已预览/已下发），已下发使用苔绿描边与浅色渐变。
- **信息层级**：实况卡（最醒目）→ 画布（核心载体）→ 抽屉（详情补充），页面滚动使用统一动态毛玻璃顶栏。

---

## 10. 精简与修复记录

1. **移除假数据 GIS 地图**：总览、资源台账、适宜性评估三页的示意地图替换为真实地块清单（`.parcel-rail`），点击仍联动右侧详情；删除 `GisMap` 引用与地图专用函数。
2. **分页去冗余**：`Pager` 由拖拽 + 弹簧 + 圆点轨道改为“上一页 / 当前页 / 下一页 + 总数”，保留最小可用交互。
3. **页面主次压缩**：环境数据页描述缩短为一句，指标卡替代统计条，抽屉承载细节；总览页去掉地图图层切换与地图气泡动作。
4. **服务稳定性**：全部服务改为分离进程启动（不再随终端退出而中断），并补充 `start-all.ps1` 中的 `agri-stress`、`agri-env-forecast`。
5. **异常测试数据清理**：移除了两条明显失真的孤立温度测试记录（46.5/47.0℃，无对应湿度/土壤通道），避免曲线被单点污染。

---

## 11. 运行与验证

```powershell
# 1) 初始化新增库表
mysql -uroot -p123456 < sql/agri_stress_forecast.sql

# 2) 打包
mvn -DskipTests package

# 3) 启动（脚本已含 10 个服务）
powershell -File scripts/start-all.ps1

# 4) 前端
cd web-vue && npm install && npm run dev   # 开发
npm run build                              # 生产构建（dist 由 9090 托管）
```

已验证：

- 10 个服务全部注册 Nacos，端口 8080~8089 可达。
- `/api/v1/stress/timeline` 返回多通道曲线、阈值、色带与最新诊断。
- 实时诊断：地块 1 输出“干旱 · 中度 · 90 分钟 · 调控设备未动作”，生成 2 条处方。
- 推演任务：4 通道 × 24 点、置信度 HIGH、气象源降级；预胁迫窗口 2 个（干旱 HIGH / 强光 MEDIUM）；3 套预案差异化生成。
- 预案下发命中 `IRRIGATION` 设备（affected=1）；处方下发生成 `t_farm_task`。
- 前端 11 个导航页面均正常渲染，控制台无错误。
