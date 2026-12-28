# 农业数字底座 DDD 重构设计文档

> 范围：原 `agri-data` 重构为 `agri-resource`（农业资源主微服务），新增 `agri-suitability`（农业适宜性评估微服务），并保留原有环境/土地资源数据基线与其他微服务兼容契约。
> 交付物：领域模型、事件契约、数据库脚本、OpenAPI 3.0 文档、可运行代码与端到端验证记录。

---

## 0. 交付概览

| 模块 | 端口 | 数据库 | 定位 |
| --- | --- | --- | --- |
| `agri-contracts` | — | — | 统一契约：ApiResponse/PageQuery/PageResult/ErrorCode、DTO、领域事件信封、Protobuf、JSON Schema |
| `agri-resource` | 8084 | `agri_resource` | 农业资源主服务：地块台账、土壤/气象/环境指标元数据、校验/统计、快照/归档/审计、事件发布 |
| `agri-suitability` | 8087 | `agri_suitability` | 农业适宜性评估：作物适宜性评分、种植区划研判、风险预警；事件驱动自动重算并回写绑定 |
| `agri-gateway` | 8080 | — | 新增 `/api/v1/parcels/**` 等路由到 `agri-resource`，`/api/v1/suitability/**` 路由到 `agri-suitability`，保留 `/data/**` 兼容 |
| `agri-alert` | 8085 | `agri_alert` | 仅必要改动：`DataClient` 的服务名 `agri-data` → `agri-resource`，`/data/**` 契约不变 |

关键文件：

- SQL 初始化脚本：[agri_resource_suitability.sql](../sql/agri_resource_suitability.sql)
- OpenAPI 导出：[agri-resource.json](openapi/agri-resource.json)、[agri-suitability.json](openapi/agri-suitability.json)
- 契约模块：`agri-contracts/src/main/proto/**`、`agri-contracts/src/main/resources/schemas/**`
- 服务源码：`agri-resource/`、`agri-suitability/`

---

## 1. 背景与业务闭环

原 `agri-data` 只承担 `t_sensor_data` 的建表、上报、查询展示，缺少资源台账治理、数据校验、版本溯源和业务决策能力。

重构后形成完整业务闭环：

```
资源采集（地块台账 / 土壤 / 气象 / 环境指标）
   → 领域事件（parcel.updated / env.updated）
   → 适宜性评估（评分 / 区划 / 风险预警）
   → 结果回写绑定（Feign + 事件双通道）
   → 种植辅助决策（主推作物 / 备选作物 / 风险处置建议）
   → 数据快照与归档可追溯
```

原有环境数据基线（`agri_data.t_sensor_data` 504 条）与地块基线（`agri_farm.t_farm` 4 个地块）已迁移保留，原库不删除；原 `/data/**` 接口与响应字段（`id/deviceNo/farmId/metric/value/unit/collectTime`，`metric` 为中文指标名）保持不变，前端与 `agri-alert` 零改动（除 Feign 服务名）。

---

## 2. 服务依赖图

```mermaid
graph TB
    FE["web-vue 控制台 :9090"] --> GW["agri-gateway :8080<br/>统一入口 / 路由 / CORS"]
    GW --> USER["agri-user :8081"]
    GW --> FARM["agri-farm :8082"]
    GW --> DEVICE["agri-device :8083"]
    GW --> RES["agri-resource :8084<br/>农业资源主服务"]
    GW --> ALERT["agri-alert :8085"]
    GW --> MARKET["agri-market :8086"]
    GW --> SUIT["agri-suitability :8087<br/>适宜性评估服务"]

    RES -- "Feign 设备校验+心跳(降级放行)" --> DEVICE
    ALERT -- "Feign /data/latest 兼容读取" --> RES
    SUIT -- "Feign 拉取资源基线/地块清单" --> RES
    SUIT -- "Feign 回写评估绑定(主通道)" --> RES

    RES <-- "MQ: resource.parcel.updated / resource.env.updated" --> MQ[("RabbitMQ :5672<br/>agri.domain.exchange")]
    SUIT --> MQ
    RES -- "MQ: suitability.evaluated / risk.warning(事件补偿)" --> MQ

    RES --> DB1[("MySQL agri_resource<br/>领域表/归档表/快照表/审计/Outbox")]
    SUIT --> DB2[("MySQL agri_suitability<br/>评估/风险/参数知识库/幂等/任务日志")]

    RES -. "注册/配置" .-> NACOS[("Nacos :8848<br/>discovery + config")]
    SUIT -. "注册/配置" .-> NACOS
    GW -.-> NACOS
```

- **弱耦合**：`agri-suitability` 不直连 `agri_resource` 数据库，只通过标准 DTO Feign 拉取/回写，通过标准事件订阅变更；资源服务不依赖评估服务的数据库或实现。
- **网关边界**：`/api/v1/internal/**` 仅供服务间 Feign 调用，**不配置网关路由**，避免外部直接访问内部回写接口。
- **熔断降级**：`agri-suitability → agri-resource` 使用 `FallbackFactory` 返回标准错误码 `50300`；`agri-resource → agri-device` 不可用时上报降级放行并记录告警，避免采集数据丢失。

---

## 3. 事件流向图

### 3.1 环境指标上报 → 自动重算 → 回写闭环

```mermaid
sequenceDiagram
    autonumber
    participant C as 客户端/传感器
    participant GW as agri-gateway
    participant R as agri-resource
    participant OB as t_event_outbox
    participant MQ as RabbitMQ TopicExchange<br/>agri.domain.exchange
    participant S as agri-suitability
    participant DB as agri_suitability
    participant RD as agri-resource 绑定表

    C->>GW: POST /api/v1/env-metrics/report（或 /data/report）
    GW->>R: 转发
    R->>R: 指标定义解析 + 有效范围校验 + 设备校验(Feign/降级)
    R->>R: 幂等检查(deviceNo+metricCode+collectTime 唯一)
    R->>R: 写入 t_env_metric
    R->>OB: 同事务写入 DomainEvent(resource.env.updated)
    R-->>GW: 200 ApiResponse(EnvMetricDTO)
    Note over R,OB: 事务提交后立即投递；失败由 OutboxRelay 每3s退避重试
    R->>MQ: routingKey=resource.env.updated（持久化消息）
    MQ->>S: agri.suitability.resource.queue
    S->>DB: INSERT IGNORE t_event_consume_log（eventId 幂等去重）
    S->>S: ParcelRecalcDispatcher 防抖(默认1200ms，同地块合并)
    S->>R: Feign GET /api/v1/internal/parcels/{id}/baseline
    R->>R: 资源基线聚合 + 固化 t_resource_snapshot + dataVersion(SHA-256)
    R-->>S: ParcelBaselineDTO
    S->>S: ScoringEngine 七维加权评分 / 作物排名 / 区划 / 风险计算
    S->>S: dataVersion 幂等检查（未变化且非force则跳过重算）
    S->>DB: 写入 t_suitability_assessment + t_suitability_risk
    S->>R: Feign POST /api/v1/internal/parcels/{id}/suitability-binding（主回写）
    R->>RD: upsert t_suitability_binding（评估编号/时间乱序保护）
    S->>MQ: 发布 suitability.evaluated（及有风险时 suitability.risk.warning）
    MQ->>R: agri.resource.suitability.queue
    R->>R: INSERT IGNORE t_event_consume_log
    R->>RD: 事件兜底幂等 upsert 绑定
```

### 3.2 地块台账/土壤/气象变更

```mermaid
flowchart LR
    A["POST/PUT/DELETE /api/v1/parcels"] --> B["ParcelCommandService<br/>乐观锁 version / 旧版本写入 t_land_parcel_archive"]
    B --> C["生成 t_resource_snapshot 快照"]
    C --> D["Outbox: resource.parcel.updated<br/>changeType=CREATE/UPDATE/DELETE"]
    E["POST/PUT /api/v1/soil-profiles"] --> F["Outbox: resource.parcel.updated<br/>changeType=SOIL_UPDATE"]
    G["POST /api/v1/weather-observations"] --> H["Outbox: resource.parcel.updated<br/>changeType=WEATHER_UPDATE"]
    D --> I["agri.domain.exchange"]
    F --> I
    H --> I
    I --> J["agri.suitability.resource.queue"]
    J --> K["幂等去重 + 防抖 → 自动重算 → 回写绑定"]
```

### 3.3 事件拓扑清单

| 交换器 | 类型 | 路由键 | 队列 | 消费方 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `agri.domain.exchange` | topic | `resource.parcel.updated` | `agri.suitability.resource.queue` | agri-suitability | 地块/土壤/气象变更触发重算 |
| `agri.domain.exchange` | topic | `resource.env.updated` | `agri.suitability.resource.queue` | agri-suitability | 环境指标更新触发重算 |
| `agri.domain.exchange` | topic | `suitability.evaluated` | `agri.resource.suitability.queue` | agri-resource | 评估结果事件回写兜底 |
| `agri.domain.exchange` | topic | `suitability.risk.warning` | `agri.resource.suitability.queue` | agri-resource | 风险预警事件（记录/后续可扩展告警联动） |
| `agri.domain.dlx` | direct | `agri.suitability.resource.dlq` | `agri.suitability.resource.dlq` | 运维/补偿 | 评估侧消费死信 |
| `agri.domain.dlx` | direct | `agri.resource.suitability.dlq` | `agri.resource.suitability.dlq` | 运维/补偿 | 资源侧消费死信 |

事件信封（统一 `DomainEvent<T>`）：`eventId`（全局唯一、消费幂等键）、`eventType`、`eventVersion`、`occurredAt`、`traceId`、`source`、`payload`。

---

## 4. 核心领域模型（DDD）

### 4.1 限界上下文划分

| 限界上下文 | 微服务 | 核心职责 | 通用语言 |
| --- | --- | --- | --- |
| 资源台账上下文 | agri-resource | 地块主数据、土壤/气象元数据、环境指标时序、数据校验、快照归档 | 地块 LandParcel、土壤画像 SoilProfile、气象观测 WeatherObservation、环境指标 EnvMetric、指标定义 MetricDefinition |
| 适宜性评估上下文 | agri-suitability | 作物适宜性评分、种植区划、风险预警、评估结果 | 评估 Assessment、风险 SuitabilityRisk、作物参数 CropSuitabilityProfile、评分引擎 ScoringEngine、等级 Grade、风险等级 RiskLevel |

### 4.2 聚合根 / 实体 / 值对象

**agri-resource：**

```mermaid
classDiagram
    class LandParcel {
      <<AggregateRoot>>
      +Long id
      +String parcelNo
      +String name
      +BigDecimal area
      +String cropType
      +Integer version
      +String traceId
    }
    class SoilProfile {
      <<Entity/ValueObject>>
      +BigDecimal ph
      +BigDecimal organicMatter
      +BigDecimal nitrogen
      +BigDecimal phosphorus
      +BigDecimal potassium
      +BigDecimal moisture
    }
    class WeatherObservation {
      <<Entity>>
      +BigDecimal temperature
      +BigDecimal humidity
      +BigDecimal rainfall
      +BigDecimal lightIntensity
      +BigDecimal windSpeed
      +BigDecimal co2
    }
    class EnvMetric {
      <<Entity>>
      +String deviceNo
      +String metricCode
      +BigDecimal value
      +LocalDateTime collectTime
    }
    class MetricDefinition {
      <<ReferenceData>>
      +String metricCode
      +BigDecimal validMin/Max
      +BigDecimal optimalMin/Max
    }
    class ResourceSnapshot {
      <<Snapshot>>
      +String snapshotNo
      +String payload
      +String dataVersion
      +String checksum
    }
    class SuitabilityBinding {
      <<ReadModel/Association>>
      +Long parcelId
      +String assessmentNo
      +BigDecimal totalScore
      +String grade
      +String riskLevel
    }
    LandParcel "1" --> "0..n" SoilProfile : 采样记录
    LandParcel "1" --> "0..n" WeatherObservation : 气象观测
    LandParcel "1" --> "0..n" EnvMetric : 指标时序
    LandParcel "1" --> "0..n" ResourceSnapshot : 版本快照
    LandParcel "1" --> "0..1" SuitabilityBinding : 弱耦合关联
    EnvMetric ..> MetricDefinition : 口径/校验
```

- 聚合根：`LandParcel`，聚合内变更不变量校验（面积 > 0、pH 0~14、版本乐观锁、编码唯一）。
- 领域事件：`ParcelUpdatedPayload`、`EnvMetricUpdatedPayload`。
- 领域服务/应用服务：`ParcelCommandService`（写）、`ParcelQueryService`（读）、`EnvMetricCommandService`（校验+幂等+事件）、`EnvMetricQueryService`（统计+旧契约适配）、`ResourceBaselineService`（基线聚合）、`ResourceSnapshotService`（快照固化和数据版本）、`SuitabilityBindingService`（回写幂等）。

**agri-suitability：**

```mermaid
classDiagram
    class SuitabilityAssessment {
      <<AggregateRoot>>
      +String assessmentNo
      +Long parcelId
      +String primaryCrop
      +BigDecimal totalScore
      +String grade
      +String riskLevel
      +String zoneType
      +String resourceDataVersion
      +Long snapshotId
      +String triggerType
      +List~DimensionScoreDTO~ dimensions
      +List~CropScoreDTO~ ranking
      +List~RiskWarningDTO~ risks
    }
    class SuitabilityRisk {
      <<Entity>>
      +String riskCode
      +String riskType
      +String level
      +BigDecimal currentValue
      +String suggestion
    }
    class CropSuitabilityProfile {
      <<ReferenceData/KnowledgeBase>>
      +String cropCode
      +String cropName
      +指标最优/安全区间
      +BigDecimal weightTemp...weightOm
    }
    class ScoringEngine {
      <<DomainService>>
      +buildIndicators(baseline) ResourceIndicators
      +evaluate(profile, indicators) CropEvaluation
    }
    class Grade {
      <<ValueObject/Enum>>
      EXCELLENT 高度适宜 >=85
      GOOD 适宜 >=70
      FAIR 勉强适宜 >=55
      POOR 不适宜 <55
    }
    class RiskLevel {
      <<ValueObject/Enum>>
      LOW / MEDIUM / HIGH / CRITICAL
    }
    class ResourceIndicators {
      <<ValueObject>>
      temp / humidity / soilMoisture
      light / ph / co2 / organicMatter
    }
    SuitabilityAssessment "1" *-- "0..n" SuitabilityRisk : 聚合内实体
    ScoringEngine ..> CropSuitabilityProfile : 读取阈值
    ScoringEngine ..> ResourceIndicators : 评分输入
    ScoringEngine ..> CropEvaluation : 评估结果
    SuitabilityAssessment ..> Grade : 等级
    SuitabilityAssessment ..> RiskLevel : 综合风险
```

评分模型（七维加权，权重合计 1.0）：温度 0.20、空气湿度 0.10、土壤湿度 0.15、光照 0.15、土壤 pH 0.15、CO2 0.10、有机质 0.15。单维规则：最优区间 100 分；安全区间按线性衰减（距最优边界越远分越低，边界 40 分）；超出安全区间 0 分并产生 HIGH 风险；最优区间外但安全区间内产生 MEDIUM 风险；数据缺失维度可产生 LOW 数据完备性风险。等级映射区划类型：`EXCELLENT→OPTIMAL`、`GOOD→SUITABLE`、`FAIR→MARGINAL`、`POOR→UNSUITABLE`。

### 4.3 分层结构

```
agri-resource / agri-suitability
├── interfaces        REST 控制器、请求 DTO、统一异常处理（OpenAPI3 注解）
├── application       应用服务（Command/Query 分离）、装配器、调度器、基线/快照服务
├── domain            model（聚合根/实体/枚举值对象）、repository（端口接口）、service（ScoringEngine）
└── infrastructure    persistence（Mapper/Repository 适配器）、mq（Rabbit 拓扑/Outbox/监听）、
                      client（Feign 客户端 + FallbackFactory）、config（OpenAPI/Sentinel/Sleuth/线程池）
```

---

## 5. 数据库设计

### 5.1 分层策略

| 分层 | 表 | 说明 |
| --- | --- | --- |
| 领域表 | `t_land_parcel`、`t_soil_metadata`、`t_weather_metadata`、`t_env_metric`、`t_metric_definition`、`t_suitability_binding`、`t_crop_suitability_profile`、`t_suitability_assessment`、`t_suitability_risk` | 当前有效业务数据 |
| 归档表 | `t_land_parcel_archive`、`t_env_metric_archive` | 地块每次更新归档旧版本；超期（默认 180 天）环境指标定时归档 |
| 快照表 | `t_resource_snapshot` | 资源基线 JSON + `data_version`(SHA-256) + `checksum`，评估溯源与版本判定 |
| 治理表 | `t_operation_audit`、`t_event_outbox`、`t_event_consume_log`、`t_idempotent_record`、`t_schedule_task_log` | 操作审计、事件发件箱、消费幂等、命令幂等、调度日志 |

通用溯源/审计字段：`version`（数据版本/乐观锁）、`trace_id`（链路ID）、`source`（数据来源：BASELINE/MANUAL/SENSOR/SYSTEM…）、`created_by`、`updated_by`、`create_time`、`update_time`、`deleted`（逻辑删除）。

### 5.2 agri_resource 库

| 表名 | 类型 | 关键字段 | 关键约束/索引 |
| --- | --- | --- | --- |
| `t_land_parcel` | 领域表/聚合根 | id, parcel_no, farm_id, user_id, name, area, address, crop_type, farm_type, soil_type, irrigation_type, status, longitude, latitude, version, source, trace_id, created_by, updated_by, create_time, update_time, deleted | `parcel_no` 唯一；`idx_parcel_user/crop/type` |
| `t_soil_metadata` | 领域表 | id, parcel_id, soil_type, ph, organic_matter, nitrogen, phosphorus, potassium, moisture, sampling_depth, sampling_time, version, source, trace_id… | `idx_soil_parcel(parcel_id, sampling_time)` |
| `t_weather_metadata` | 领域表 | id, parcel_id, temperature, humidity, rainfall, light_intensity, wind_speed, co2, collect_time, version, source, trace_id… | `idx_weather_parcel(parcel_id, collect_time)` |
| `t_metric_definition` | 领域表/参考数据 | id, metric_code, metric_name, unit, category, valid_min, valid_max, optimal_min, optimal_max, enabled, description… | `metric_code` 唯一；初始化 6 项：TEMP/HUMIDITY/SOIL_MOISTURE/LIGHT/CO2/SOIL_PH |
| `t_env_metric` | 领域表/时序 | id, parcel_id, farm_id, device_no, metric_code, metric_name, value, unit, collect_time, quality, version, source, trace_id, created_by, create_time | `uk_metric_idempotent(device_no, metric_code, collect_time)` 幂等；`idx_metric_parcel_time(parcel_id, metric_code, collect_time)`；`idx_metric_collect_time` |
| `t_land_parcel_archive` | 归档表 | archive_id + 地块全字段 + version, archived_time, archived_by | `idx_archive_parcel(parcel_id, version)` |
| `t_env_metric_archive` | 归档表 | archive_id, original_id + 指标全字段 + archived_time | `idx_env_archive_parcel_time(parcel_id, metric_code, collect_time)` |
| `t_resource_snapshot` | 快照表 | id, snapshot_no, parcel_id, version, payload, data_version, checksum, source, trace_id, created_by, create_time | `snapshot_no` 唯一；`idx_snapshot_parcel_time(parcel_id, create_time)` |
| `t_suitability_binding` | 领域表/关联 | id, parcel_id, assessment_id, assessment_no, crop_name, total_score, grade, risk_level, risk_count, recommended_crop, zone_type, evaluated_at, assessment_version, source, trace_id, created_by, updated_by, create_time, update_time | `parcel_id` 唯一（一个地块一个最新绑定）；`idx_binding_assessment` |
| `t_operation_audit` | 治理表 | id, module, action, biz_id, operator, trace_id, request_summary, result, error_msg, cost_ms, client_ip, create_time | `idx_audit_module_time`、`idx_audit_trace` |
| `t_event_outbox` | 治理表 | id, event_id, event_type, routing_key, payload, status(0待投递/1已投递/2失败), retry_count, next_retry_time, last_error, trace_id, create_time, update_time | `event_id` 唯一；`idx_outbox_status_retry` |
| `t_event_consume_log` | 治理表 | event_id(PK), event_type, consumer, trace_id, consume_time | `INSERT IGNORE` 实现消费幂等 |

基线迁移：`t_land_parcel` 显式保留 4 个地块（id=1..4，沿用原 `farm_id`）；`t_env_metric` 通过 `INSERT ... SELECT` 从 `agri_data.t_sensor_data` 迁移 504 条历史数据并映射 `metric_code`；`t_soil_metadata`、`t_weather_metadata`、`t_metric_definition` 初始化演示基线。

### 5.3 agri_suitability 库

| 表名 | 类型 | 关键字段 | 关键约束/索引 |
| --- | --- | --- | --- |
| `t_crop_suitability_profile` | 领域表/参数知识库 | id, crop_code, crop_name, category, 七类指标 opt_min/max 与 abs_min/max, 七个权重, description, enabled, version… | `crop_code`、`crop_name` 唯一；初始化番茄/黄瓜/生菜/苹果 |
| `t_suitability_assessment` | 领域表/聚合根 | id, assessment_no, parcel_id, farm_id, parcel_name, current_crop, primary_crop, total_score, grade, risk_level, risk_count, recommended_crop, zone_type, dimension_scores(JSON), crop_ranking(JSON), advice, resource_data_version, snapshot_id, trigger_type, baseline_json, trace_id, source, created_by, create_time, version, deleted | `assessment_no` 唯一；`idx_assess_parcel_time`、`idx_assess_grade`、`idx_assess_risk` |
| `t_suitability_risk` | 领域表/聚合内实体 | id, assessment_id, parcel_id, crop_name, risk_code, risk_type, level, metric_code, metric_name, current_value, threshold_desc, message, suggestion, create_time | `idx_risk_assessment`、`idx_risk_parcel` |
| `t_event_consume_log` | 治理表 | event_id(PK), event_type, consumer, payload_hash, trace_id, status, error_msg, consume_time | 事件幂等 |
| `t_idempotent_record` | 治理表 | id, idempotency_key, request_type, result_ref, status(PROCESSING/DONE), create_time, update_time | `idempotency_key` 唯一 |
| `t_schedule_task_log` | 治理表 | id, task_name, trigger_type, total_count, success_count, skipped_count, fail_count, start_time, end_time, cost_ms, remark | 定时任务执行审计 |

---

## 6. 接口清单

### 6.1 统一契约规范

- 统一响应：`ApiResponse<T>{ code, msg, data, traceId, timestamp }`；`code=200` 成功，`msg` 兼容原前端，`traceId` 贯穿全链路。
- 统一分页：`page`（默认1）、`size`（默认10，上限200）、`sort=字段,asc|desc`（服务端按字段白名单映射数据库列，防注入）、`keyword`；返回 `PageResult<T>{ records,total,page,size,pages,sort }`。
- 过滤：各查询接口通过明确 query 参数过滤（如 `parcelId/cropType/farmType/status/soilType/metric/deviceNo/startTime/endTime/grade/riskLevel`）。
- 统一错误码：

| 错误码 | 含义 | 典型场景 |
| --- | --- | --- |
| 200 | 成功 | — |
| 40000 | 请求参数错误 | JSON/时间格式错误 |
| 40001 | 数据校验失败 | Bean Validation、未知指标 |
| 40002 | 数据超出有效范围 | 温度 999℃ 超出 80℃ 上限 |
| 40400 | 资源不存在 | 地块/设备/评估记录不存在 |
| 40900 | 数据版本冲突/重复 | 乐观锁冲突、唯一编码冲突、幂等键处理中 |
| 42900 | 请求过于频繁 | Sentinel 流控触发 |
| 50000 | 系统内部错误 | 未预期异常 |
| 50002 | 适宜性评估失败 | 未配置作物参数等 |
| 50300 | 依赖服务不可用（降级） | Feign FallbackFactory 降级标记；资源服务降级时评估返回该码 |

- 契约文件：Java DTO/事件在 `agri-contracts`；Protobuf 在 `agri-contracts/src/main/proto/agri/**`；JSON Schema 在 `agri-contracts/src/main/resources/schemas/**`；运行期 OpenAPI 3.0 文档位于各服务 `/v3/api-docs` 与 `/swagger-ui.html`，已导出到 `docs/openapi/`。

### 6.2 agri-resource（端口 8084，网关路由 `/api/v1/parcels/**` 等与 `/data/**`）

| 方法 | 路径 | 类型 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/v1/parcels` | 命令 | 新增地块（校验/编码唯一/建档快照/发布 `resource.parcel.updated`） |
| PUT | `/api/v1/parcels/{id}` | 命令 | 更新地块（版本乐观锁、旧版本归档、快照、事件） |
| DELETE | `/api/v1/parcels/{id}?version=` | 命令 | 逻辑删除（归档、事件 changeType=DELETE） |
| GET | `/api/v1/parcels` | 查询 | 分页/排序/关键字/作物/类型/状态/土壤过滤 |
| GET | `/api/v1/parcels/{id}` | 查询 | 地块详情 |
| GET | `/api/v1/parcels/{id}/baseline` | 查询 | 地块资源基线聚合 + 固化快照 |
| GET | `/api/v1/parcels/{id}/snapshots?limit=` | 查询 | 快照列表 |
| POST | `/api/v1/parcels/{id}/snapshots` | 命令 | 手动生成快照 |
| GET | `/api/v1/parcels/{id}/suitability` | 查询 | 查询适宜性评估绑定结果 |
| POST | `/api/v1/soil-profiles` | 命令 | 新增土壤采样记录（发布 SOIL_UPDATE 事件） |
| PUT | `/api/v1/soil-profiles/{id}` | 命令 | 更新土壤记录（乐观锁 + 事件） |
| GET | `/api/v1/soil-profiles?parcelId=&page=&size=&sort=` | 查询 | 土壤记录分页 |
| GET | `/api/v1/soil-profiles/{id}` | 查询 | 土壤记录详情 |
| POST | `/api/v1/weather-observations` | 命令 | 新增气象观测（发布 WEATHER_UPDATE 事件） |
| GET | `/api/v1/weather-observations?parcelId=&page=&size=&sort=` | 查询 | 气象观测分页 |
| POST | `/api/v1/env-metrics/report` | 命令 | 环境指标上报（校验/设备/幂等/事件） |
| GET | `/api/v1/env-metrics` | 查询 | 指标分页/过滤（parcelId/farmId/metric/deviceNo/startTime/endTime）/排序 |
| GET | `/api/v1/env-metrics/latest?parcelId=` | 查询 | 各指标最新值 |
| GET | `/api/v1/env-metrics/stats/daily?parcelId=&metric=&days=` | 查询 | 日均曲线 |
| GET | `/api/v1/env-metrics/stats/summary?parcelId=` | 查询 | 指标汇总统计 |
| GET | `/api/v1/metric-definitions` | 查询 | 指标元数据定义 |
| GET | `/api/v1/internal/parcels/{id}/baseline` | 内部查询 | 供 agri-suitability Feign 拉取（网关不暴露） |
| POST | `/api/v1/internal/parcels/{id}/suitability-binding` | 内部命令 | 供 agri-suitability Feign 回写绑定（网关不暴露） |
| POST | `/data/report` | 兼容命令 | 兼容原上报契约，返回旧结构（中文 metric） |
| GET | `/data?farmId=&metric=&limit=` | 兼容查询 | 兼容原列表 |
| GET | `/data/latest?farmId=` | 兼容查询 | 兼容原最新值（`agri-alert` 依赖） |
| GET | `/data/stats/daily?farmId=&metric=&days=` | 兼容查询 | 兼容原日均 |
| GET | `/data/stats/summary?farmId=` | 兼容查询 | 兼容原统计 |

### 6.3 agri-suitability（端口 8087，网关路由 `/api/v1/suitability/**`）

| 方法 | 路径 | 类型 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/v1/suitability/assessments` | 命令 | 单地块评估；支持 `Idempotency-Key` 幂等；`force=false` 时基线版本未变返回历史结果 |
| POST | `/api/v1/suitability/assessments/batch` | 命令 | 批量评估（单地块失败不影响其他） |
| GET | `/api/v1/suitability/assessments` | 查询 | 分页查询评估（parcelId/grade/riskLevel/cropName 过滤 + 排序） |
| GET | `/api/v1/suitability/assessments/{id}` | 查询 | 评估详情（维度得分/作物排名/风险明细/建议） |
| GET | `/api/v1/suitability/parcels/{parcelId}/latest` | 查询 | 地块最新评估 |
| GET | `/api/v1/suitability/parcels/{parcelId}/zoning` | 查询 | 种植区划研判（无评估时即时计算） |
| GET | `/api/v1/suitability/parcels/{parcelId}/risks` | 查询 | 最新风险评估明细 |
| GET | `/api/v1/suitability/crops` | 查询 | 作物适宜性参数知识库 |
| GET | `/api/v1/suitability/stats/overview` | 查询 | 评估概览（总量/覆盖地块/均分/等级分布/风险分布） |

### 6.4 网关路由变更（agri-gateway）

| 路由 ID | 目标服务 | Path 断言 |
| --- | --- | --- |
| `agri-resource` | `lb://agri-resource` | `/data/**`, `/api/v1/parcels/**`, `/api/v1/soil-profiles/**`, `/api/v1/weather-observations/**`, `/api/v1/env-metrics/**`, `/api/v1/metric-definitions/**` |
| `agri-suitability` | `lb://agri-suitability` | `/api/v1/suitability/**` |

---

## 7. 非功能与落地设计

### 7.1 配置中心（Nacos Config）

- 两个新服务 `bootstrap.yml` 接入 `127.0.0.1:8848`，`group=DEFAULT_GROUP`、`file-extension=yaml`、`refresh-enabled=true`、`fail-fast=false`（Nacos 不可用时使用本地 `application.yml` 默认值）。
- 已发布配置：`agri-resource.yaml`（归档保留天数、Outbox 投递间隔、Sentinel QPS）、`agri-suitability.yaml`（每日核对 cron、事件防抖窗口、Sentinel QPS）；启动日志可见 `[Nacos Config] Listening config: dataId=agri-resource.yaml`。

### 7.2 链路追踪与日志埋点

- 接入 Spring Cloud Sleuth（采样率 1.0），日志模板输出 `[%X{traceId},%X{spanId}]`；`TraceIdFilter` 兜底透传/生成 `X-Trace-Id` 并写入响应头；`ApiResponse.traceId` 返回当前链路ID；Feign/Rabbit 调用自动携带 B3 链路头；异常、审计、事件信封、快照、评估记录均落库 `trace_id`。
- 日志文件位于 `logs/agri-resource.log`、`logs/agri-suitability.log`，可直接检索 traceId 串联跨服务调用。

### 7.3 限流熔断

- 限流：Sentinel 编程式资源 `SentinelGuard` + `FlowRuleManager` 规则（`resourceParcelCommand`、`resourceEnvReport`、`internalBaseline`、`suitabilityAssess`），QPS 阈值可由 Nacos 配置；触发返回 `42900`。
- 熔断降级：OpenFeign 开启 `feign.sentinel.enabled=true`；`DeviceClientFallback` 标记 `50300` 由上报业务降级放行；`ResourceClientFallbackFactory` 统一返回 `50300` 标准降级响应，评估服务明确抛出降级错误码，避免级联雪崩。

### 7.4 数据同步策略

1. **增量同步**：资源域变更同事务写 Outbox，提交后即时投递 MQ；评估域消费后防抖重算。
2. **全量核对**：`ScheduledAssessmentJob` 每日 02:00 通过 Feign 拉取全部地块清单，逐一拉取基线评估；仅当 `resourceDataVersion` 或主作物变化才新增评估（幂等跳过），实现最终一致对账。
3. **回写双通道**：评估完成先 Feign 同步回写资源绑定表；同时发布 `suitability.evaluated` 事件，资源服务消费做兜底幂等 upsert，Feign 失败不影响最终一致。
4. **快照溯源**：每次创建/更新地块、获取基线、手动/日切快照均固化 `t_resource_snapshot`，评估记录保存 `snapshot_id` 与 `baseline_json`，可完整复现评估输入。

### 7.5 幂等设计

| 场景 | 幂等键/机制 | 实现 |
| --- | --- | --- |
| 传感器/人工指标上报 | `(device_no, metric_code, collect_time)` 唯一索引 + 先查后插 + 唯一键冲突返回已有记录 | `t_env_metric` / `EnvMetricCommandService` |
| MQ 事件消费 | `eventId` 主键 + `INSERT IGNORE` | 两侧 `t_event_consume_log` |
| 评估自动重算 | `resourceDataVersion`(SHA-256) + `primaryCrop` 与最新评估比对 | `AssessmentCommandService` |
| 手动评估命令 | 请求头 `Idempotency-Key` + `t_idempotent_record`（PROCESSING/DONE + resultRef） | `evaluateIdempotent` |
| 评估结果回写 | `parcel_id` 唯一 + 同 `assessmentNo` 直接返回 + `evaluatedAt` 旧值不覆盖新值 | `SuitabilityBindingService` |
| 地块更新 | `version` 乐观锁 + 归档旧版本 | `LandParcelRepository.updateWithVersion` |
| Outbox 投递 | 状态机 0→1/失败回退重试 + `retry_count` 指数退避，超上限置 2 | `OutboxRelay` |

### 7.6 定时任务调度

| 服务 | 任务 | 默认 cron（可 Nacos 覆盖） | 说明 |
| --- | --- | --- | --- |
| agri-resource | Outbox 重试投递 | 每 3000ms | 扫描待投递事件，最多 50 条/批，退避重试上限 10 次 |
| agri-resource | 环境指标归档 | `0 30 2 * * ?` | 超 `retain-days=180` 天数据迁移 `t_env_metric_archive` 并清理领域表 |
| agri-resource | 地块资源快照日切 | `0 0 2 * * ?` | 全部地块生成 `SCHEDULED` 快照 |
| agri-suitability | 全量基线核对重算 | `0 0 2 * * ?` | 遍历全部地块，版本未变跳过，结果记录 `t_schedule_task_log` |
| agri-suitability | 事件消费记录清理 | `0 0 3 * * ?` | 清理 30 天前幂等记录 |
| agri-suitability | 事件防抖调度 | 事件触发后 1200ms | 同地块窗口期内多个事件合并为一次重算 |

---

## 8. 落地运行与验证

### 8.1 初始化与启动

1. 前置：MySQL（127.0.0.1:3306 root/123456）、Nacos（127.0.0.1:8848）、RabbitMQ（127.0.0.1:5672 guest/guest，Windows 可安装为服务 `RabbitMQ`）。
2. 初始化数据库（保留原 `agri_data` / `agri_farm` 基线库）：
   ```bash
   mysql -uroot -p123456 --default-character-set=utf8mb4 < sql/agri_resource_suitability.sql
   ```
3. 发布 Nacos 配置（可选，缺省使用 application.yml 默认值）：`agri-resource.yaml`、`agri-suitability.yaml`。
4. 打包：`mvn -DskipTests -pl agri-contracts,agri-resource,agri-suitability,agri-gateway,agri-alert -am clean package`。
5. 启动：`scripts/start-all.ps1`（Windows）或 `scripts/linux/start-all.sh`（已更新为 8 个微服务，含 8084/8087，前置需 RabbitMQ）。
6. 访问：网关 `http://127.0.0.1:8080`；OpenAPI：`http://127.0.0.1:8084/swagger-ui.html`、`http://127.0.0.1:8087/swagger-ui.html`；前端仍为 `http://127.0.0.1:9090` 或 `npm run dev`。

### 8.2 本次端到端验证结果（实际执行）

| 验证项 | 结果 |
| --- | --- |
| 8 个服务注册 Nacos | `agri-resource`、`agri-suitability` 与原有 6 个服务全部在线 |
| 数据基线迁移 | `t_land_parcel` 4 条；`t_env_metric` 504 条（来自 `agri_data.t_sensor_data`）；作物参数 4 条 |
| 兼容 `/data/latest`、`/data/report` | 通过网关返回 200，字段与旧契约一致（中文指标名、`yyyy-MM-dd HH:mm:ss`）；重复上报命中幂等返回原记录 id=1 |
| 新接口分页/排序/过滤 | `GET /api/v1/parcels?page=1&size=2&sort=area,desc`、`GET /api/v1/env-metrics?metric=TEMP&sort=collectTime,desc` 正确返回 `total/page/size/pages/sort` |
| 手动评估 + 回写 | 地块1评估 `AS2026122810062492C7BC`，评分/等级/排名/区划/建议完整；`/api/v1/parcels/1/suitability` 同步可见，`source=FEIGN` |
| 命令幂等 | 相同 `Idempotency-Key` 重复请求返回同一 `assessmentNo` |
| 事件驱动重算 | 上报温度 47.0℃ 后约 5 秒自动生成 `trigger=EVENT` 新评估，得分 79.66（GOOD），风险 `TEMP_HIGH(HIGH)` + `HUMIDITY_LOW(MEDIUM)`，绑定同步更新 |
| 地块新增/更新事件链路 | 新增地块 id=5 自动生成快照与 EVENT 评估、绑定；更新后版本 1→2，归档表新增 1 条，再次自动重算为新名称 |
| 乐观锁 | 使用旧版本更新返回 `code=40900`「数据版本冲突，当前版本：2」 |
| Outbox 可靠性 | `t_event_outbox` 4 条事件 `status=1` 全部投递成功，`trace_id` 可关联审计与消费记录 |
| 操作审计 | `t_operation_audit` 记录 `env_metric_report`、`parcel_create`、`parcel_update` 等，含 operator/result/cost_ms/trace_id |
| 快照 | `t_resource_snapshot` 12+ 条，`dataVersion` 为 SHA-256 摘要 |
| OpenAPI 3.0 | 导出 `docs/openapi/agri-resource.json`（21 个 Path）、`agri-suitability.json`（8 个 Path） |
| 评估统计 | `GET /api/v1/suitability/stats/overview` 返回评估总量/覆盖地块/均分/等级与风险分布 |

### 8.3 交付文件索引

| 路径 | 说明 |
| --- | --- |
| `agri-contracts/` | 统一契约模块（DTO、事件、错误码、分页、proto、JSON Schema） |
| `agri-resource/` | 资源主服务源码与配置 |
| `agri-suitability/` | 适宜性评估服务源码与配置 |
| `sql/agri_resource_suitability.sql` | 两库建表 + 基线迁移/初始化脚本 |
| `docs/agri-digital-foundation-design.md` | 本文档 |
| `docs/openapi/*.json` | 运行期导出的 OpenAPI 3.0 契约 |
| `agri-gateway/src/main/resources/application.yml` | 网关路由调整 |
| `agri-alert/src/main/java/com/agri/alert/client/DataClient.java` | Feign 服务名必要调整（一行） |
| `scripts/start-all.ps1`、`scripts/linux/start-all.sh` | 启停脚本更新（新增 8087） |
