# 智慧农业数字底座 · 统一交互与动效规范

> 文档版本：v1.0.0  
> 适用前端：`web-vue`（Vue 3 + Vite + vue-router hash 模式）  
> 覆盖范围：`agri-gateway`、`agri-user`、`agri-resource`、`agri-suitability`、`agri-farm`、`agri-device`、`agri-alert`、`agri-market` 全部业务页面与跨服务跳转  
> 规范数据源：`web-vue/src/motion/spec.js`（页面「系统管理 / 交互中枢」直接消费）  
> 设计语言：低饱和农业自然色系 · 深浅双主题 · 克制、精致、有巧思 · 科研政企专业感

---

## 1. 总则

### 1.1 设计目标

1. **统一语言**：所有页面、组件、弹层与跨微服务跳转共享同一套动效调度器、弹簧物理参数与视觉令牌，不出现模块自制缓动。
2. **动效服务认知**：动效只用于解释状态变化、数据流向与任务流转；信息层级优先于装饰，禁止常驻循环晃动、禁止遮挡业务数据。
3. **克制的高级感**：低振幅、低饱和、短时序、可中断；动效强度可在全局一键降低或关闭。
4. **物理真实**：位移、缩放、旋转、尺寸变化全部由弹簧物理方程积分得到，拒绝固定 `cubic-bezier` 作为主导出场曲线。
5. **跨服务连续**：GIS 地块作为空间锚点，跨服务下钻通过同源 Morph 保持视觉锚点连续，异步任务通过灵动岛统一追踪。
6. **无障碍优先**：支持 `prefers-reduced-motion`、全局动效开关、三档强度、键盘路径与语义 ARIA。

### 1.2 设计语言基线

| 类别 | 浅色主题 | 深色主题 | 说明 |
| --- | --- | --- | --- |
| 页面底色 | `#edf0eb` / `#e6eae4` | `#0a120e` / `#0d1712` | 暖灰绿纸感底，降低长时间值守疲劳 |
| 主色（松绿） | `#2b7a5b` / `#1a5d45` | `#63bb96` / `#8bd0b2` | 主操作、运行中、完成态 |
| 辅助蓝 | `#47788a` | `#7ba9b9` | 数据/信息类语义 |
| 赭橙预警 | `#b17a3f` / `#bd7d3e` | `#d7a264` / `#dba15e` | 预警、注意、降级 |
| 陶红告警 | `#b25f52` / `#ba5649` | `#dc8a7c` / `#e28376` | 严重告警、失败、报错 |
| 正文 / 次级 / 弱化 | `#2e3d35` / `#687a70` / `#94a198` | `#c8d5cc` / `#8ca095` / `#62766a` | 三级文字对比 |
| 面板表面 | `rgba(251,252,249,.84)` | `rgba(18,29,23,.84)` | 轻磨砂面板 |
| 分隔线 | `rgba(23,52,37,.11)` | `rgba(213,235,221,.11)` | 低对比分隔 |

- **字体**：标题宋体衬线 `Noto Serif SC / Songti SC / STSong / SimSun`，正文 `Inter / PingFang SC / Microsoft YaHei`，数字与指标 `DIN Alternate / Bahnschrift`。
- **圆角**：`8 / 12 / 16 / 20px` 四档；液态玻璃与灵动岛按组件单独参数化。
- **主题切换**：`document.documentElement.dataset.theme = 'light' | 'dark'`，所有颜色变量、地图底图配色、玻璃基底同步切换；选择持久化在 `localStorage`，首次进入跟随系统 `prefers-color-scheme`。

---

## 2. 统一动效架构

### 2.1 分层结构

```text
motion/spring.js        质量-阻尼-刚度积分器、三套预设、颜色插值、物理 springEasing
        │
motion/manager.js       全局动效调度中心
        │               ├─ enabled / intensity / preset / params / theme / parallax
        │               ├─ pointer / scrollInfo 全局能量采样
        │               ├─ CSS 变量输出（--spring-ease-* / --pnx / --scroll-progress 等）
        │               └─ localStorage 持久化（smart-agri-motion-v1）
        ├── motion/directives.js   v-spring-reveal / v-spring-hover / v-morph-target
        ├── motion/particles.js    粒子式状态弥散
        ├── motion/morph.js        同源转场状态机（配合 MorphOverlay.vue）
        ├── composables/useTasks.js 任务总线 + 灵动岛（配合 TaskIsland.vue）
        └── 组件层：LiquidGlass / DismissPanel / RubberScroll / Pager / GisMap /
                    SegmentedControl / VariableProgress / ScoreRing / Icon / LineChart
```

所有 10 个业务页面（总览、资源台账、适宜性评估、农场地块、设备监管、环境分析、告警看板、农品商城、系统管理、登录）均直接消费上述底层，无页面级独立动效实现。

### 2.2 全局调度管理器

文件：`web-vue/src/motion/manager.js`

| 设置项 | 默认值 | 取值范围 | 行为 |
| --- | --- | --- | --- |
| `enabled` 动效总开关 | `true` | boolean | 关闭后所有弹簧 `immediate` 落位，关闭粒子生成、视差归零、Icon 仅瞬时替换 |
| `intensity` 动效强度 | `1`（系统要求减少动效时为 `0.4`） | `0.2 ~ 1` | 线性缩放视差、粒子数量、位移幅度；`< 0.6` 视为「降低强度」，自动抬高阻尼比抑制过冲 |
| `preset` 当前弹簧预设 | `smooth` | `snappy / smooth / bouncy` | 全局默认弹簧来源 |
| `params` 自定义物理参数 | 各预设默认值 | 刚度 `60~760`、阻尼 `6~80`、质量 `0.3~2.6` | 面板可逐项调节并持久化 |
| `theme` 主题 | 跟随系统 | `light / dark` | 写入 `<html data-theme>` |
| `parallax` 视差开关 | `true` | boolean | 与动效总开关独立控制 |

**持久化**：`localStorage` key `smart-agri-motion-v1`，写入延迟 120ms 防抖；隐私模式写入异常静默忽略。

**实际生效状态**：`<html data-motion="full | reduced | off">`，其中 `reduced` 的判定为 `intensity < 0.6 || prefers-reduced-motion`，`off` 为总开关关闭。

**全局 CSS 变量输出**：

| 变量 | 来源 | 用途 |
| --- | --- | --- |
| `--motion-scale` | `intensityScale()` | 组件内幅度缩放 |
| `--motion-intensity` | `motion.intensity` | 强度读数与自定义样式 |
| `--parallax-scale` | `enabled && parallax ? intensity : 0` | 视差倍率 |
| `--spring-ease-snappy / smooth / bouncy` | 物理积分采样生成的 `linear()` 序列 | 仅用于无法逐帧驱动的 CSS 属性（如 `border-radius`、背景、开关滑块） |
| `--spring-ease` | 当前预设对应曲线；`intensity < 0.6` 时为无过冲线性序列 | 通用兜底 |
| `--pnx` / `--pny` | 归一化指针坐标 `-1 ~ 1` | 环境光斑、视差层 |
| `--pointer-energy` | 指针速度能量 `0~1`，140ms 无移动衰减 | 液态玻璃形变 |
| `--scroll-progress` | `clamp(scrollY / 180, 0, 1)` | 动态毛玻璃厚度 |
| `--scroll-y` / `--scroll-energy` | 滚动距离 / 滚动速度能量（140ms 衰减） | 液态玻璃、动态毛玻璃 |

### 2.3 动效触发分级

| 级别 | 场景 | 动效范围 | 约束 |
| --- | --- | --- | --- |
| L0 环境层 | 登录页品牌背景、总览环境光斑 | 极低幅连续漂浮（仅登录页装饰浮卡） | 不承载信息，`prefers-reduced-motion` 下停止 |
| L1 交互层 | hover、选中、拖拽、滚动越界 | 液态玻璃、弹簧 hover、橡皮筋、锚点跟随、图标单次微动画 | 可随时中断，幅度 ≤ 12px / ≤ 6° |
| L2 状态层 | 数据刷新、任务推进、保存/同步完成 | 分段进度、粒子弥散、灵动岛胶囊、锚点流体重置 | 不阻塞操作，完成反馈 ≤ 0.9s |
| L3 转场层 | 跨微服务下钻、详情弹窗/抽屉 | 同源 Morph、DismissPanel 手势退场、页面淡入 | 目标内容始终可被无动效路径到达 |

### 2.4 性能与层级约束

- 只驱动 `transform`、`opacity`、`filter`、`backdrop-filter` 与 CSS 变量；不触发布局抖动的逐帧属性（`width/height` 仅用于灵动岛单元素壳层）。
- 弹簧循环使用 `requestAnimationFrame`，切后台恢复时 `dt` 上限 48ms，防止累计跳变。
- 粒子 DOM 最多存活 1250ms；任务列表最多保留 8 条。
- 全屏浮层层级：顶栏 `z-index 30`，灵动岛 `165`，DismissPanel `220`，MorphOverlay `450`，粒子层位于最上层且 `pointer-events: none`。

---

## 3. 十二项动效规范

> 每项统一按「使用场景 / 触发条件 / 物理参数阈值 / 时序顺序 / 无障碍降级 / 组件原型」描述。

### 3.1 Liquid Glass 液态玻璃形变动画

**使用场景**

- 全局悬浮面板、顶栏动效浮层（`MotionPopover`）、筛选浮条（资源台账 / 设备监管 / 环境分析 / 告警看板）。
- 详情弹窗、侧边抽屉（`DismissPanel` 内部基底）、灵动岛展开面板。
- GIS 地图地块点击气泡（`GisMap` 内 `.gis-bubble`）。
- 登录页登录卡、动效实验室玻璃示例。

**触发条件**

- 指针进入/移动（hover 弹簧 + 指针能量）。
- 页面向下滚动（`scrollInfo.energy` 与 `progress`）。
- 拖拽地图或面板（滚动/指针能量叠加）。
- 深浅主题切换（实时切换玻璃基色与高光）。

**物理参数与阈值**

| 参数 | 数值 / 公式 |
| --- | --- |
| 基准底色透明度 `baseA` | `panel .64 / popover .70 / modal .76 / bubble .62 / pill .58` |
| 基准模糊 `baseB` | `panel 18px / popover 22px / modal 28px / bubble 16px / pill 14px` |
| 实际透明度 `alpha` | `clamp(baseA + progress*(dark?0.08:0.10) + hover*0.04 - d*0.09, 0.38, 0.90)` |
| 实际模糊 `blur` | `baseB + round(d*8 + progress*5 + hover*2)` |
| 形变强度目标 `d` | `clamp((hover*0.36 + (pointer.energy*0.5 + scroll.energy*0.55)*(0.35 + hover*0.65)) * deform, 0, 1.6) * intensity` |
| 位移场强度 | `feDisplacementMap.scale = 1.8 + clamp(d, 0, 1.5) * 9` → `1.8 ~ 15.3` |
| 噪声基频 | `feTurbulence.baseFrequency = (0.011 + d*0.006) (0.016 + d*0.009)`，2 octaves，seed 11 |
| 位移场滤镜区域 | `x/y -20%`，`width/height 140%`，防止边缘裁切溢边 |
| 悬停 / 形变驱动 | 均使用 `Smooth` 弹簧（240 / 30 / 1.0） |
| 圆角 | 由 `radius` prop 控制，不随形变溢出 |

**时序顺序**

1. `pointerenter`：hover 弹簧 0→1（Smooth），形变泵启动。
2. `pointermove`：记录高光坐标 `--lg-mx / --lg-my`，同帧更新指针能量并叠加到形变目标。
3. 滚动或拖拽期间：形变弹簧在 1 帧内响应能量变化，边缘位移场平滑扩张。
4. `pointerleave`：hover 与形变目标归 0，约 180–320ms 内收敛回静态磨砂。
5. 主题切换：玻璃 RGB、描边、高光在 0.6s 颜色过渡内完成切换。

**无障碍降级**

- 总开关关闭 / `intensity <= 0.08`：形变位移归 0，保留静态磨砂、描边与高光，不产生持续滤镜抖动。
- 降低强度：`d` 按 `intensity` 线性缩小；噪声与位移幅度同步变小。
- `prefers-reduced-motion`：首次进入默认强度 0.4，形变收敛；不阻断任何操作。

**组件原型描述**

```text
<component :is="tag" class="lg lg--{variant}" :style="--lg-radius / --lg-alpha / --lg-blur / --lg-deform / --lg-mx / --lg-my / --lg-filter">
  ├─ svg.lg-defs > filter#uid（feTurbulence → feDisplacementMap）
  ├─ span.lg-base      背景底色 + backdrop-filter 模糊
  ├─ span.lg-edge      边缘层，应用 url(#uid) 位移场形成流体边沿
  ├─ span.lg-rim       1px 内描边，深浅主题自适应
  ├─ span.lg-specular  指针高光（径向渐变随 --lg-mx/--lg-my）
  └─ div.lg-content    业务内容（默认插槽）
```

- Props：`tag`、`variant(panel|popover|modal|bubble|pill)`、`interactive`、`radius`、`deform`、`elevation(0|1|2)`。
- 文件：`components/LiquidGlass.vue`，样式 `styles/motion.css` 第 1 节。

---

### 3.2 Spring 弹簧物理动画

**使用场景**

- 卡片/面板/列表条目入场（`v-spring-reveal`）。
- 卡片悬浮位移与缩放（`v-spring-hover`）。
- 侧边栏导航、抽屉面板推拉、模态框与表单面板入场退场。
- 弹簧进度驱动的任意属性：灵动岛壳层形变、Morph 幽灵卡片、地图平移/缩放、分段控件滑块、进度数值、得分环、拖拽回弹。

**触发条件**

- 组件挂载并进入视口（`IntersectionObserver`，`threshold` 默认 0.12）。
- 鼠标 hover / 指针离开。
- 面板打开/关闭、列表新增条目、选中项切换、拖拽释放。

**物理参数与阈值**

弹簧方程：`m * a = -k * (x - target) - c * v`，固定子步长 `1/180s` 积分，`dt` 上限 `48ms`，收敛阈值 `|x-target| < 0.0012 && |v| < 0.015`。

| 预设 | 刚度 k | 阻尼 c | 质量 m | 阻尼比 ζ | 特征 | 典型用途 |
| --- | --- | --- | --- | --- | --- | --- |
| Snappy | 560 | 40 | 0.9 | ≈0.89 | 利落、几乎无过冲 | 按钮反馈、分段滑块、进度数值、缩放、越界归位 |
| Smooth | 240 | 30 | 1.0 | ≈0.97 | 克制、临界阻尼 | 面板位移、玻璃悬停、Morph、锚点跟随、灵动岛展开 |
| Bouncy | 320 | 17 | 1.0 | ≈0.47 | 弹性、轻微过冲 | 卡片入场、收起胶囊、分页归位、地图越界回弹 |

- **自定义参数范围**：刚度 `60~760`（步进 10）、阻尼 `6~80`（步进 1）、质量 `0.3~2.6`（步进 0.05），可在「系统管理 / 全局动效调度」实时调节、预览曲线并一键恢复。
- **可中断与速度继承**：同一元素再次触发时，新弹簧以当前值和当前速度作为初值（`from` + 现有 velocity），不出现跳变。
- **降强度修正**：`intensity < 1` 时按 `targetZeta = min(1.08, ζ + (1 - ζ) * (1 - intensity) * 0.95)` 反向求阻尼，使过冲随强度降低而收敛；`enabled = false` 时 `immediate` 立即落位。
- **CSS 物理曲线兜底**：对 `border-radius`、`max-height` 等属性，以 1/240s 积分、每 1/60s 采样 1.35s 生成 `linear()` 序列；降低强度时强制阻尼 ≥ 临界阻尼 × 1.02。

**时序顺序**

1. 挂载/进入视口 → 读取 `preset`（指令可覆盖）→ 计算入场初值（位移、缩放、旋转）。
2. 延迟 `delay`（列表 stagger 建议 30–40ms/项）后启动弹簧。
3. 逐帧积分 → 同步写入 `transform / opacity`。
4. 达到静止阈值 → 清理内联 transform，交还 CSS。
5. hover：`pointerenter` 目标 1，`pointerleave` 目标 0；可中途反转。

**无障碍降级**

- 总开关关闭：所有弹簧 `immediate` 落位，无位移、无缩放、无过冲；`v-spring-reveal` 不设初始透明。
- 降低强度：位移/缩放幅度按 `0.35 + 0.65 * intensity` 衰减，阻尼比抬高，视觉接近淡入。
- 触屏 `pointerType === 'touch'` 不触发 hover 弹簧。
- `prefers-reduced-motion`：默认强度降至 0.4；`data-motion="reduced"` 下 CSS 曲线无过冲。

**组件原型描述**

- `motion/spring.js`：`createSpring({ from, to, stiffness, damping, mass, velocity, restDelta, restSpeed, immediate, onUpdate, onComplete })` 返回 `{ setTarget, stop, value, velocity, running, destroy }`。
- `motion/manager.js`：`createManagedSpring(opt)` 自动注入当前预设与降级参数。
- `motion/directives.js`：
  - `v-spring-reveal="{ delay, y, x, scale, rotate, preset, threshold }"`：入场位移默认 `y:16`、缩放 `0.975`。
  - `v-spring-hover="{ scale, y, x, rotate }"`：与 reveal 合成同一 transform（translate3d + rotate + scale），互不覆盖。
- 文件：`motion/spring.js`、`motion/manager.js`、`motion/directives.js`。

---

### 3.3 Rubber-band 橡皮筋边界回弹动画

**使用场景**

- 横向筛选标签条 / 指标切换条（`RubberScroll axis="x"`）。
- 纵向滚动容器（`RubberScroll axis="y"`）。
- GIS 地图拖拽画布越界（`GisMap`）。
- 分页器拖拽翻页与两端越界（`Pager`）。
- 侧边抽屉/弹窗反向拖拽（`DismissPanel` 反向阻尼）。

**触发条件**

- 滚动/拖拽到达内容边界后继续向外拉。
- 分页轨道按住拖动超过 4px，且超过两端时触发边界阻尼。
- 地图平移触碰平移限位后继续拖拽。
- 松手或停止滚轮 110ms。

**物理参数与阈值**

| 组件 | 越界阻力公式 | 上限 | 归位弹簧 | 其他阈值 |
| --- | --- | --- | --- | --- |
| `RubberScroll` | `sign(d) * min(maxStretch, sqrt(|d|) * 4.4)` | 默认 46px（演示 42px） | Snappy | 滚轮停止 110ms 归位；拖拽开始阈值 6px；纵向明显手势不拦截 |
| `GisMap` | `sign(over) * min(34, sqrt(|over|) * 4.2)` | 34（SVG 坐标） | Bouncy | 平移范围 `x=(zoom-1)*320+28`、`y=(zoom-1)*190+18`；缩放 1~1.45，Snappy |
| `Pager` | 端点 `sign(dx) * min(48, sqrt(|dx|) * 3.6)`；页间 `clamp(dx, -72, 72)` | 48 / 72px | Bouncy | 拖动 4px 进入拖拽；±42px 切换上一页/下一页；切换延迟 90ms |
| `DismissPanel` | 反向拖动 `max(-22, primary * 0.16)`；正向最大 `total * 1.08` | 反向 22px | Bouncy（未达阈值回位） | 关闭阈值 28% 或速度 0.55px/ms |

越界采用开方衰减，保证永远不溢出差值上限；不阻断正常方向滚动/翻页/平移。

**时序顺序**

1. 检测到达边界且分量向外 → 累加越界量 → 开方映射为拉伸位移。
2. 松手（或滚轮停止 110ms）→ 弹簧目标归 0。
3. 分页达到 42px → 先视觉回弹，90ms 后切换页码。
4. 地图松手 → 弹簧将 pan 夹回合法范围（Bouncy 带回弹）。
5. 抽屉未达阈值 → Bouncy 回到关闭偏移 0；达到阈值 → 直接进入关闭弹簧。

**无障碍降级**

- 总开关关闭：`RubberScroll` 归位位移为 0，保留原生滚动；`GisMap` 平移不产生越界拉伸；`Pager` 不产生越界位移，仍支持点击翻页。
- 降低强度：弹簧归位无过冲（高阻尼）。
- 触屏与鼠标统一通过 Pointer Events 支持。

**组件原型描述**

- `components/RubberScroll.vue`：根 `.rubber-scroll.rubber--x|y` > `.rubber-inner`；横向监听 `wheel`（非 passive）、`pointerdown/move/up/cancel`；`viewport.style.setProperty('--rubber', value)` 供样式联动。
- `components/Pager.vue`：`.pager-track` 内 `.pager-pill` 由弹簧 `translate3d` 驱动，含页码点阵与总数。
- `components/GisMap.vue`：内联 SVG 分层 `terrain / fields / labels`，`panTransform` 作用于 SVG 组；含 zoom 加减与复位。
- `components/DismissPanel.vue`：手势进度同时驱动位移/透明/缩放/模糊。

---

### 3.4 同源连续卡片缩放转场动画（Same-source Morph）

**使用场景**

- 总览页选中地块洞察面板 / 地图气泡 → 资源台账详情（key `parcel-{id}`）。
- 总览页地块行 / 洞察面板 → 适宜性评估目标卡。
- 资源台账地块卡片 / 地图气泡 → 适宜性评估详情。
- 适宜性评估目标卡 / 历史记录 → 资源台账基线详情。
- 资源台账新增/评估按钮触发的跨服务下钻。

**触发条件**

- 用户点击来源卡片/行/气泡/按钮，调用 `useMorph().go(to, { el, key, title, meta, tone, icon })`。
- 目标页面挂载后由 `v-morph-target="'parcel-' + id"` 注册落点。
- 动效关闭、无来源矩形、目标未注册（如空态）时自动降级普通路由。

**物理参数与阈值**

| 参数 | 数值 |
| --- | --- |
| 来源/目标矩形 | `getBoundingClientRect()` 实时快照，目标挂载后再用 `requestAnimationFrame` 双帧复测 |
| 幽灵卡片位置/尺寸 | 按弹簧进度 `p` 对 `x / y / w / h / radius` 逐项 `lerp` |
| 圆角 | `lerp(min(18, from.h/2), min(24, to.h/2), p)` |
| 主弹簧 | Smooth（240 / 30 / 1.0） |
| 内容切换 | 紧凑内容透明度 `clamp(1 - p*3.2, 0, 1)`；完整内容 `clamp(p*2.4 - 0.55, 0, 1)` |
| 浮层 | `z-index: 450`，`pointer-events: none`，带 18px 毛玻璃与高光条 |
| 等待超时 | 900ms 未找到目标 → 进入 fade，260ms 后清理 |

**时序顺序**

1. `t=0`：点击时记录来源矩形 → 激活 `morphState`（`phase='wait'`）→ `router.push(to)`。
2. 目标页面挂载，`v-morph-target` 指令注册落点 → 目标元素以 0.18s 过渡隐藏，取目标矩形 → `phase='morph'`。
3. `MorphOverlay` 启动 Smooth 弹簧 0→1，幽灵卡片从来源形变到目标，内容由紧凑标题切换为详情骨架。
4. 弹簧完成 → 等待 90ms → `finishMorph()`：恢复目标真实内容（0.22s 淡入），浮层消失。
5. 260ms 后清理目标内联样式与转场状态。
6. 异常/无落点：900ms 进入 fade，或直接普通路由跳转。

**无障碍降级**

- 总开关关闭：`beginMorph` 直接 `router.push`，无幽灵层。
- 降低强度：仍保持位置连续性，但弹簧无过冲，缩短视觉停留。
- 页面切换本身只做透明度 + 轻微模糊（`page-spring`），不改变几何位置，避免与 Morph 叠加割裂。
- 键盘/读屏：本质是同路由跳转，目标页标题与 URL query `parcel` 保持语义一致。

**组件原型描述**

```text
useMorph().go(to, { el, key, title, meta, tone, icon })
        ↓ 记录 from 矩形
motion/morph.js 状态机：idle → wait → morph → fade → idle
        ↓
MorphOverlay.vue（Teleport body）
  └─ .morph-layer
       └─ .morph-ghost[style: left/top/width/height/borderRadius]
            ├─ .morph-shine
            ├─ .morph-compact（图标 + 标题）
            └─ .morph-full（同源转场标题 + 详情骨架）
目标页面：v-morph-target="'parcel-' + id"
```

- 文件：`motion/morph.js`、`components/MorphOverlay.vue`、`motion/directives.js`、`App.vue`。

---

### 3.5 SF Symbol 图标微动画库

**使用场景**

- 设备在线/离线状态指示、告警级别标签、任务状态图标（运行/完成/失败）。
- 功能按钮（主题切换、动效调度、退出、刷新、巡检）。
- 导航激活态、分段控件激活图标、登录按钮加载图标。
- 登录页错误提示图标。

**触发条件**

- 状态变更（`active` 由 false→true）、`trigger` 计数变化（任务 id/status）、`hover`（按钮类）、图标 `name` 替换、加载中旋转。
- 常驻界面不持续循环播放；同一图标在一次状态变化中只播放一次。

**物理参数与阈值**

| 类型 | 振幅 / 效果 | 时长 | 曲线 / 触发 |
| --- | --- | --- | --- |
| 呼吸 breathe | `scale 1 → 1.035 → 1` | 0.95s | `--ease-soft`，加载/持续激活态 |
| 脉冲 pulse | `scale 1 → 1.12 → 0.985 → 1` | 0.82s | 微回弹曲线，完成/成功单次反馈 |
| 摇摆 wobble | `rotate 0 → -6° → 5° → -2.5° → 0` | 0.72s | ease-in-out，告警/错误/提醒 |
| 平滑替换 replace | 旧图标淡出缩小旋转 + 模糊 2px；新图标淡入放大旋转 + 模糊 2px | 旧 0.32s / 新 0.34s | 交叉叠层，360ms 后移除旧层 |
| hover pulse | `scale 1 → 1.12 → 1` | 0.70s（wobble 类 0.62s） | 仅鼠标指针触发 |
| 播放保护 | 单次播放计时 1050ms 后自动复位 | — | 同帧最多 1 个图标播放 |

**时序顺序**

1. 监听 `active` / `trigger` / `name` 变化。
2. `requestAnimationFrame` 后设置 `.is-playing`（或 `.is-swapping`），避免同步重排丢帧。
3. 动画结束或 1050ms 兜底定时器移除播放态。
4. 替换：保留 `previous` 路径作为旧层，新层同步挂载，360ms 后清空旧层。

**无障碍降级**

- 总开关关闭：`[data-motion='off'] .icon-layer` 动画禁用；替换时直接显示新图标。
- 降低强度（`data-motion='reduced'`）：脉冲与摇摆统一降级为呼吸动画（仅温和缩放，不旋转）。
- 图标均带 `currentColor` 与文本标签/`aria-label`，不以动画作为唯一状态表达。

**组件原型描述**

- `components/Icon.vue`：全量内联 SVG 路径集合（业务、导航、状态、操作约 60+ 图标）；根 `.app-icon`，内部 `.icon-layer`；替换时生成 `.icon-old` + 新层。
- Props：`name`、`size`、`strokeWidth`、`anim(''|breathe|pulse|wobble|replace)`、`active`、`trigger`、`hover`。
- CSS 动画定义位于 `styles/motion.css` 顶部。

---

### 3.6 Parallax 视差分层深度动画

**使用场景**

- GIS 地块看板（总览 / 资源台账 / 适宜性评估）为核心场景。
- 全局环境光斑背景（`.ambient-bg` 的 `orb-a / orb-b`）。
- GIS 选中气泡与悬浮控件层。

**触发条件**

- 全局 `pointermove` 更新归一化指针 `pointer.nx / ny`。
- 页面滚动产生 `scrollInfo`。
- 视差总开关开启且动效开启。

**物理参数与阈值**

| 层级 | 视差系数 X / Y | 实现 |
| --- | --- | --- |
| 地形背景层 terrain | `5 / 3.5` | SVG `<g>` `translate` |
| 地块图层 fields | `11 / 7` | SVG `<g>` `translate` |
| 标注/边界层 labels | `17 / 11` | SVG `<g>` `translate` |
| 悬浮控件/气泡层 | `-9 / -6`（气泡另叠加 `+11 / +7` 指针偏移） | `translate3d` |
| 环境光斑 orb-a | `-16 / -12` | CSS `var(--pnx/--pny)` |
| 环境光斑 orb-b | `+12 / +9` | CSS `var(--pnx/--pny)` |
| 总倍率 k | `motion.enabled && motion.parallax ? motion.intensity : 0` | 线性缩放所有系数 |

**时序顺序**

1. 指针移动 → 更新 `pointer.nx/ny` 与 CSS 变量 `--pnx/--pny`，同帧写入 `layerShift` 与 `bulkStyle`。
2. 地块锚点弹簧仍按自身物理跟随；视差仅叠加在渲染层，不改变业务坐标。
3. 关闭视差或动效 → `k = 0`，所有层同一帧归位。

**无障碍降级**

- 关闭动效或关闭视差开关：`pFactor = 0`，所有层系数归 0；环境光斑变量归零后静止。
- 降低强度：系数随 `intensity` 线性缩小。
- `prefers-reduced-motion`：`--parallax-scale` 随强度降至 0.4。
- 视差幅度上限 ≤ 17px，不造成晕动或影响点击命中。

**组件原型描述**

- `components/GisMap.vue`：三层 SVG `<g>`（`terrain / fields / labels`）独立绑定 `translate`；气泡与选中环使用 `bulk` 反向视差。
- `styles/main.css` `.ambient-bg .orb-a/.orb-b`：基于 `--pnx/--pny` 的 CSS 位移；`grid-glow` 为静态网格。
- 无独立组件，通过 `pointer` 响应式对象与 CSS 变量共享。

---

### 3.7 灵动岛胶囊 Morph 拓扑变形动画

**使用场景**

- 所有微服务异步任务统一反馈：适宜性单地块/批量评估、全域数据同步、报表 CSV 导出、告警规则巡检、地块快照生成、订单创建、登录验证、健康巡检。
- 轻提示通知（原 toast 统一收敛）：成功、告警、错误、信息。
- 顶栏任务入口：收起为胶囊，点击展开进度面板。

**触发条件**

- 任务创建（`startTask` / `trackTask`）、任务推进（自动/手动 `updateTask`）、完成/失败（`completeTask` / `failTask`）。
- 轻提示（`notify` / `toast`）。
- 用户点击胶囊（`toggleIsland`）、点击外部、按 ESC、点击任务跳转路由。

**物理参数与阈值**

| 参数 | 数值 |
| --- | --- |
| 胶囊锚点 | 顶栏占位 `.island-slot`，`236 × 38px`，圆角 `19px` |
| 展开面板 | 宽 `min(432, vw - 24)`；高 `clamp(64 + rows*94 + (notice?44:0) + 36, 180, 468)`；圆角 `22px`；`rows = min(tasks, 3)` |
| 位置 | `top: 10px`，右边缘与胶囊锚点右边缘对齐（最小距视口 12px） |
| 形变弹簧 | 展开 Smooth；收起 Bouncy |
| 高度弹簧 | 列表/通知变化时额外以 Smooth 弹簧更新面板高度 |
| 内容切换 | 胶囊透明度 `clamp(1 - morph*2.4, 0, 1)`；面板透明度 `clamp((morph - 0.42)*2.4, 0, 1)` |
| 交互接管 | `morph < 0.35` 胶囊可点；`morph > 0.55` 面板可交互 |
| 伪进度 | 真实结果返回前按 140ms 间隔平滑逼近上限 88%，避免假进度直达 100% |
| 自动收起 | 全部完成且非手动保持 → 2100ms；失败 → 2400ms；轻提示 3600ms 自动消失 |
| 任务保留 | 最多 8 条，前插新任务；面板展示最近 3 条 |

**时序顺序**

1. `startTask`：写入任务（标题、服务、kind、路由、traceId、steps）→ `expanded = true` → `TaskIsland` 测量锚点 → 形变弹簧 0→1。
2. 任务推进：进度条（分段变量色彩）按 Snappy 弹簧更新；步骤节点按进度分段激活（`phase = floor(progress/100 * steps.length)`）。
3. 完成/失败：写结果 → 从灵动岛锚点触发粒子弥散（成功柔绿、告警橙红）→ 启动自动收起定时器。
4. 收起：形变弹簧 1→0，胶囊恢复文案（运行中最前一条 / 最近通知 / 任务中心）。
5. 点击任务或通知：先收起灵动岛，再带上 `route + query` 跳转来源页面；`/system` 任务日志可回顾并回跳。

**无障碍降级**

- 总开关关闭：无形变过程，直接切换展开面板；通知变为静态胶囊文本，自动消失时间不变。
- 降低强度：形变过程更快、更接近淡入；高度变化无过冲。
- `role="region"` + 动态 `aria-label`，胶囊按钮带 `aria-expanded`，面板 `aria-hidden` 随展开态切换。
- 支持 ESC 与点击外部收起，不强制用户操作。

**组件原型描述**

```text
AppHeader → <TaskIsland />
  ├─ div.island-slot（顶栏占位，供测量锚点）
  └─ Teleport body 单壳层 .island-shell（left/top/width/height/borderRadius 由弹簧进度插值）
       ├─ span.island-edge
       ├─ button.island-pill（orb + 文案 + 运行数 + chevron）
       └─ div.island-panel
            ├─ header.island-head（beacon + 标题 + 关闭）
            ├─ task 列表（task-row + VariableProgress + 步骤链 + error）
            ├─ button.island-notice（轻提示，可带路由）
            └─ footer.island-foot（记录数 + 清除已完成 + 交互中枢）
```

- 任务总线 `composables/useTasks.js`：`startTask / updateTask / completeTask / failTask / trackTask / notify / toggleIsland / openIsland / closeIsland / clearFinished / setIslandAnchor / runningTasks / capsuleSummary`。
- 组件：`components/TaskIsland.vue`；样式 `styles/motion.css` 第 7 节。

---

### 3.8 Interactive Dismiss 手势可控交互动退场动画

**使用场景**

- 告警详情抽屉、设备详情抽屉、新增地块表单面板、新增种植批次面板、动效实验室体验面板。
- 支持 `side: right | center | bottom`：右侧抽屉、居中弹窗、底部浮层。

**触发条件**

- 鼠标左键或触屏在面板非交互区域按下并拖动。
- 关闭按钮、点击遮罩、ESC 键（保留传统路径）。

**物理参数与阈值**

| 参数 | 数值 / 规则 |
| --- | --- |
| 拖动忽略区域 | `button, input, textarea, select, a, [data-no-dismiss]` 内不启动 |
| 启动阈值 | 主方向位移 > 7px；若纵向分量 > 10px 且大于主方向则判定为滚动，取消手势 |
| 坐标映射 | `right`：横向 dx；`bottom`：纵向 dy；`center`：纵向 dy |
| 反向阻尼 | `max(-22, primary * 0.16)`，提示可取消，松手回位 |
| 正向最大偏移 | `min(total * 1.08, primary)` |
| 进度 `p` | `clamp(max(0, dragOffset) / total, 0, 1)` |
| 关闭阈值 | 距离进度 `p > 0.28` 或释放速度 `> 0.55 px/ms` |
| 右侧抽屉联动 | 位移 `(1-r)*(total+36) + dragOffset`；缩放 `1 - p*0.035`；透明 `clamp(1 - p*0.45)*clamp(r*1.2)`；模糊 `0 → 5px`（`p > 0.004` 才输出） |
| 底部浮层联动 | 位移 `(1-r)*(total+28)+dragOffset`；缩放 `1 - p*0.03`；透明 `clamp(1 - p*0.40)*clamp(r*1.2)`；模糊 `0 → 4.5px` |
| 居中弹窗联动 | 位移 `(1-r)*42+dragOffset`；缩放 `lerp(0.93,1,clamp(r))*(1-p*0.045)`；透明 `clamp(r)*(1-p*0.45)`；模糊 `0 → 5px` |
| 遮罩 | `opacity = reveal * 0.52 * (1 - p*0.78)` |
| 入场 / 退场弹簧 | 打开 Smooth；正常关闭 Snappy；未达阈值回位 Bouncy |
| 滚动锁 | 打开时锁 `body.style.overflow = hidden`，关闭/卸载恢复 |

**时序顺序**

1. 打开：`shown=true`，锁滚动，`reveal` 0→1（Smooth），面板从屏幕外/下方滑入并淡入。
2. 按下：记录起点、时间；移动超过 7px 后 `setPointerCapture`，进入拖拽态。
3. 拖动中：实时计算偏移与速度 → 更新 transform / opacity / filter / 遮罩。
4. 松手：
   - 达到阈值 → 向父级 `emit('update:open', false)` → `reveal` 1→0（Snappy）→ 清理偏移、解锁滚动、触发 `closed`。
   - 未达阈值 → Bouncy 弹簧将偏移拉回 0，面板恢复常态。
5. 反向轻拖同样显示阻尼但松手回位。
6. ESC/遮罩/关闭按钮走正常关闭弹簧。

**无障碍降级**

- 总开关关闭：拖动不再产生过程联动，直接切换开关状态；保留关闭按钮、遮罩点击、ESC。
- 降低强度：位移/缩放更克制，回位无过冲。
- 组件带 `role="dialog"`、`aria-modal="true"`，关闭按钮 `aria-label="关闭面板"`；手势为增强路径，不是唯一关闭方式。
- Pointer Events 原生兼容鼠标、触屏、触控笔。

**组件原型描述**

```text
Teleport body
  └─ .sheet-root.sheet-root--{side}
       ├─ .sheet-scrim（进度联动透明）
       └─ LiquidGlass.sheet-panel（variant=modal/popover，style 驱动位移/缩放/透明/模糊）
            ├─ .sheet-grab（顶部拖动提示条）
            ├─ header.sheet-head（eyebrow / title / subtitle / actions / close）
            └─ .sheet-body[data-sheet-scroll]（默认插槽）
```

- Props：`open(v-model:open)`、`side`、`title`、`eyebrow`、`subtitle`、`width`、`dismissible`。
- Emits：`update:open`、`closed`。
- 文件：`components/DismissPanel.vue`，样式 `styles/motion.css` 第 8 节。

---

### 3.9 Material 动态毛玻璃

**使用场景**

- 全局顶栏导航 `.topbar`（含标题、服务状态、灵动岛、主题/动效按钮、用户信息）。
- 侧边栏 `.side`（固定高磨砂基底）。
- 筛选条、表格容器、固定悬浮卡片、动态数据面板（基于 `scrollInfo.progress`）。
- 液态玻璃容器同步随滚动增厚（见 3.1）。

**触发条件**

- 页面滚动 0–180px，映射为 `--scroll-progress` 0→1。
- 主题切换（毛玻璃基色随 `--topbar-rgb` 切换）。

**物理参数与阈值**

| 属性 | 顶部（progress=0） | 滚动 180px+（progress=1） | 公式 |
| --- | --- | --- | --- |
| 顶栏模糊 | 10px | 22px | `blur(calc(10px + progress * 12px))` |
| 顶栏饱和度 | 1.15 | 1.55 | `saturate(calc(1.15 + progress * 0.4))` |
| 顶栏底色透明度 | 0.42 | 0.82 | `rgba(var(--topbar-rgb), calc(0.42 + progress * 0.4))` |
| 底边框透明度 | 0.22 | 0.77 | `rgba(var(--line-rgb), calc(0.22 + progress * 0.55))` |
| 滚动进度 | — | — | `clamp(scrollY / 180, 0, 1)` |
| 侧栏基底 | 固定 `blur(22px) saturate(1.25)` | 同左 | 不随滚动抖动 |
| Liquid Glass 滚动增量 | — | — | 透明度 `+progress * (dark?0.08:0.10)`；模糊 `+round(progress*5)` |

**时序顺序**

1. `scroll` 事件（passive）同帧写入 `--scroll-progress`。
2. CSS 直接消费变量驱动 `backdrop-filter` 与颜色，不额外触发 JS 重排。
3. 回到顶部时进度归 0，顶栏恢复通透。
4. 页面切换时随新页面滚动位置重新计算。

**无障碍降级**

- 总开关关闭：顶栏固定为中等磨砂（透明度 0.74、模糊 16px、饱和度 1.25、边框 0.45），不再随滚动变化。
- 降低强度：仍可随滚动变化，但保持高对比底色，确保文字可读。
- 浏览器不支持 `backdrop-filter` 时 `--surface` 仍具足够不透明度（≥ 0.84）保证可读。

**组件原型描述**

- `components/AppHeader.vue` + `styles/main.css` `.topbar` 规则；`motion/manager.js` 的 `onScroll` 输出 CSS 变量。
- 侧栏 `SideNav.vue` 固定玻璃质感；其余面板 `.card, .panel` 使用 `backdrop-filter: blur(16px) saturate(1.12)`。

---

### 3.10 锚点跟随流体位移动画

**使用场景**

- GIS 选中地块：选中环 + 地块气泡 + 右侧详情卡片三项联动。
- 地图数据刷新、筛选条件变化、缩放/平移后选中锚点重新贴合。
- 分段控件（指标切换、状态筛选、基线/快照切换、预设/强度切换、模式切换）。
- 评估历史记录切换、任务列表状态更新、指标卡选中联动图表。

**触发条件**

- 选中地块 ID 变化、同一地块坐标/边界刷新、地图缩放或平移。
- `SegmentedControl` 的 `modelValue` 或 `options` 变化。
- 数据刷新导致锚点坐标重算。

**物理参数与阈值**

| 对象 | 弹簧 | 说明 |
| --- | --- | --- |
| GIS 选中锚点 X / Y | Smooth（240 / 30 / 1.0） | 双轴独立弹簧，从当前 `anchor.x/y` 过渡到新点位；初次选中直接落位 |
| GIS 气泡 | 跟随 `anchor` + pan/zoom + 视差，位置 `clamp` 在视口内 | 与选中环共享同一坐标源，不闪烁 |
| SegmentedControl 滑块 X / W | Snappy（560 / 40 / 0.9） | 宽度与位置双弹簧；首次测量直接落位，窗口 resize 直接重测 |
| 选中环与气泡 | 同一 `anchor` 响应式对象 | 数据刷新时平滑吸附，不重置为硬跳 |

**时序顺序**

1. 选中项变化 → watch 捕获新坐标。
2. 初次无锚点 → 直接落位，避免从 (500,300) 飞入。
3. 后续变化 → 销毁旧弹簧，以当前值为起点启动新 Smooth 弹簧。
4. 每帧更新 `anchor.x/y` → 选中环 `transform` 与气泡 `left/top` 同步。
5. 分段控件：点击 → emit 新值 → nextTick 测量按钮位置 → Snappy 弹簧移动滑块。
6. 地图平移/缩放结束后，锚点保持在正确用户坐标，不额外弹跳。

**无障碍降级**

- 总开关关闭：`createManagedSpring` 立即落位，锚点直接更新；滑块瞬时切换。
- 降低强度：Smooth 阻尼抬高，几乎无过冲；X/Y 快速收敛。
- 控件保留 `role="tablist"` / `role="tab"` / `aria-selected`，读屏可识别选中项。
- 地图选中同时更新右侧详情卡与 `parcel` query，信息不依赖动画传达。

**组件原型描述**

- `components/GisMap.vue`：`anchor` 响应式坐标 + `anchorSpringX/Y`；选中环 `<g :transform="translate(anchor.x anchor.y)">`；气泡 `.gis-bubble` 锚定在选中环上方并受限视口边界。
- `components/SegmentedControl.vue`：根 `.seg`，滑块 `.seg-indicator` 绝对定位，`transform: translate3d(x,0,0)` + `width` 由双弹簧驱动。
- CSS：`styles/motion.css` SegmentedControl、GisMap 节。

---

### 3.11 粒子式状态弥散反馈动画

**使用场景**

- 提交保存成功、生成快照、数据同步、评估计算完成、报表导出、下单成功、巡检完成。
- 告警/失败：任务失败、接口报错、演示告警粒子。
- 作为瞬时反馈叠加在触发按钮中心或灵动岛锚点上。

**触发条件**

- `trackTask` 完成/失败、`completeTask` / `failTask`、`notify`、`toast`。
- 表单创建成功回调、动效实验室按钮。
- 只在动效开启且非 `prefers-reduced-motion` 时生成。

**物理参数与阈值**

| 参数 | 成功 / 信息 | 告警 / 错误 |
| --- | --- | --- |
| 粒子数量 | 18 × `max(0.35, intensity)` 取整 | 14 × `max(0.35, intensity)` 取整 |
| 色板 | 成功 `#6fbf93 / #9dd8b7 / #4c9c76 / #c5e7d2`；信息 `#8fb4a0 / #c4d8cb / #6f9282 / #dce8df` | 告警 `#dd955c / #e57d63 / #ecb489 / #d97f52`；错误 `#df7867 / #e59a72 / #d96a5c / #efb6a7` |
| 扩散半径 | `(26 + rand*46) * spread * (0.55 + intensity*0.45)` → 26–72px | 同左 |
| 粒径 | `2.4 ~ 6.0px` | 同左 |
| 发射角 | 360° 均分 + 随机偏移 ±0.55rad | 同左 |
| 延迟 / 时长 | 延迟 `0 ~ 70ms`；持续 `560 ~ 900ms` | 同左 |
| 重力偏移 | `dy` 额外 `-10px`，向上轻微飘散 | 同左 |
| DOM 清理 | 所有粒子 1250ms 后统一移除 | 同左 |
| 层级 | 粒子层 `pointer-events: none`，不拦截点击 | 同左 |

**时序顺序**

1. 业务成功/失败回调 → 计算触发点（元素中心或灵动岛锚点）。
2. 生成粒子批次，随机延迟后开始径向扩散并淡出。
3. 约 560–900ms 视觉消散，1250ms 清理 DOM。
4. 与任务完成态、得分环/进度条变色同时发生，不遮挡文字。

**无障碍降级**

- 总开关关闭或 `prefers-reduced-motion`：`spawn` 直接返回，不生成任何粒子。
- 降低强度：数量按强度衰减，最少约 6–7 粒，扩散距离缩短。
- 成功/失败同时有图标、颜色、文案与任务状态，粒子不是唯一反馈通道。

**组件原型描述**

- 触发：`motion/particles.js` 导出 `burstFrom(el, kind, spread)`、`burstAt(x, y, kind, spread)`、`burstToEvent(e, kind)`。
- 渲染：`components/ParticleLayer.vue` 全局挂载于 `App.vue`，读取 `particles.list`，每粒 `.particle` 定位在视口坐标并写入 CSS 变量（起点、位移、颜色、时长、延迟）。
- 样式：`styles/motion.css` ParticleLayer 节。

---

### 3.12 分段变量色彩进度动画

**使用场景**

- 灵动岛任务进度条、系统管理任务日志进度条。
- 适宜性得分进度环（总评、详情卡）、七维度得分条、风险等级指示。
- 环境指标区间、筛选统计条、动效实验室进度/得分联动。
- 告警等级与风险阶段色带。

**触发条件**

- 任务创建/推进/完成/失败，进度值变化。
- 评估得分、维度分、指标数值或阶段（空闲/运行/预警/完成/错误）变化。
- 用户拖动演示滑块或切换阶段。

**物理参数与阈值**

| 阶段 | 渐变变量色（起点 → 终点） | 语义 |
| --- | --- | --- |
| 空闲 idle | `#93a198 → #b5c0b9` | 未开始、无数据 |
| 运行 running | `#84ad96 → #2d8362` | 进行中、常态数据 |
| 预警 warn | `#d6a15f → #c8654d` | 接近阈值、需关注 |
| 完成 complete | `#62ad8b → #246f54` | 完成、优良 |
| 错误 error | `#d99261 → #c25245` | 失败、超限 |

- **进度条（VariableProgress）**：数值由 Snappy 弹簧驱动；`t = displayed/100`；整条色带起点 = `lerp(palette[0], palette[1], t*0.45)`，终点 = `lerp(palette[0], palette[1], 0.35 + t*0.65)`；每个分段（默认 16，可配置）按自身位置 `t=(i+fill*0.5)/n` 在起止色之间插值；分段填充以 `scaleX(fill)` 表达，段间 2–3px 间隙；头部半填充段可带高光。
- **得分环（ScoreRing）**：数值由 Smooth 弹簧驱动；`ScoreRing` 默认阶段判定：`score = 0 → idle`，`>= 85 → complete`，`>= 70 → warn`，否则 `error`；也支持显式传入 `stage` 覆盖。环色：`idle #aab8b0→#7f9187`、`running #a2c1af→#3e8a6b`、`warn #e0b070→#c67a46`、`error #e08f79→#bb4f44`、`complete #8bc7a9→#2f8362`，同样随数值 `t` 插值；轨道为虚线刻度，弧线 `stroke-dasharray` 绑定 `pathLength=100`。
- **阶段色插值公式**：`lerpColor(a, b, k)` 在 sRGB 空间线性插值并输出 `rgb()`。

**时序顺序**

1. 数值变化 → 启动弹簧（进度条 Snappy / 得分环 Smooth）。
2. 每帧更新 `displayed` → 重算起止色与分段颜色 → 同步渲染。
3. 阶段切换（如运行→完成/错误）→ 立即重算整套色带，颜色过渡随数值推进连续变化。
4. 完成/失败 → 进度落至 100 / 异常值，配合粒子与灵动岛状态。

**无障碍降级**

- 总开关关闭：数值直接显示目标值，阶段语义色保留（仍用颜色 + 文案/图标区分）。
- 降低强度：弹簧快速收敛，无过冲；颜色插值仍连续。
- `role="progressbar"`、`aria-valuenow/min/max`、`aria-label`；`ScoreRing` 使用 `role="img"` + `aria-label`（含得分与单位）；风险/阶段同时有文字标签，不只靠颜色。

**组件原型描述**

- `components/VariableProgress.vue`：Props `value`、`stage`、`segments`、`height`、`showValue`、`label`；结构 `.vp > .vp-head? + .vp-track > .vp-seg * n > .vp-seg-fill`。
- `components/ScoreRing.vue`：Props `score`、`size`、`stroke`、`stage`、`label`、`unit`、`decimals`；结构 `.score-ring > svg（defs 渐变 + ring-track + ring-glow + ring-arc） + .ring-center`。
- 样式：`styles/motion.css` VariableProgress / ScoreRing 节。

---

## 4. 交互架构与跨服务协同

### 4.1 状态联动

| 状态源 | 传播链 | 视觉反馈 |
| --- | --- | --- |
| 选中地块 `selectedParcelId` | GIS 地图选中环/气泡 → 右侧洞察/详情卡 → 路由 query `parcel` | 锚点 Smooth 弹簧跟随、详情区 LiquidGlass 玻璃、得分/风险进度变色 |
| 数据刷新（`refreshKey` / 列表重载） | 地图坐标重算 → 锚点重新吸附 → 统计卡/进度条更新 | 进度条弹簧更新、锚点流体吸附、任务胶囊推进 |
| 筛选条件（类型/状态/级别/搜索） | 列表 → 分页重置 → 地图图层 → 右上计数 | Segmented 滑块弹簧、列表条目 `v-spring-reveal` 层级入场 |
| 主题切换 | `<html data-theme>` → 全部 CSS 变量 → 地图配色 → 玻璃基色 | 图标 replace 动画、颜色 0.6s 平滑切换 |
| 动效设置 | manager 响应式状态 → CSS 变量 → 所有组件实时重算 | 全局立即生效，无刷新 |

### 4.2 任务同源追踪

- 任务对象字段：`id / title / subtitle / service / kind / route / query / traceId / status(running|done|error) / tone / stage / progress / steps / phase / resultMsg / error / createdAt / duration`。
- 所有业务写操作统一通过 `trackTask(meta, work)`：
  - `startTask` 自动创建任务并展开灵动岛；
  - `work({ id, update })` 可手动推进真实阶段（如 36% → 92%）；
  - 成功根据 `meta.tone`（函数或字符串）决定 `success/warn`，失败调用 `failTask`；
  - 完成后从锚点触发粒子，并把任务保留在会话列表。
- 各微服务步骤模板（`stepsTemplate`）：
  - `assessment`：`agri-resource · 聚合资源基线` → `agri-suitability · 维度评分与区划` → `agri-resource · 回写适宜性绑定`
  - `alert`：`agri-resource · 拉取最新环境值` → `agri-alert · 阈值比对与告警落库`
  - `report`：`agri-resource · 指标聚合` → `客户端 · 报表生成与导出`
  - `market`：`agri-market · 库存与订单校验` → `agri-market · 订单生成`
  - `auth`：`agri-user · 身份校验` → `agri-user · JWT 签发`
  - `snapshot`：`agri-resource · 汇总资源基线` → `agri-resource · 固化数据快照`
  - `sync`：`agri-gateway · 路由编排` → `{service} · 数据拉取与校验`
- 任务回跳：灵动岛任务项与 `/system` 任务日志均携带 `route + query`，点击关闭胶囊并跳转来源页面（如评估任务 → `/suitability?parcel=1`）。
- 健康巡检：`/system` 直接探测 7 个微服务（user / farm / device / resource / suitability / alert / market），生成 7 服务拓扑卡与延迟条，同时沉淀一条 `agri-gateway` 巡检任务。

### 4.3 跨服务下钻路径可视化

- `TraceRail.vue`：在总览洞察卡、资源详情、适宜性评估、告警抽屉中统一展示「当前数据来源 → 加工微服务 → 下游服务」链路，节点包含服务名、数据版本、快照号、traceId/回写说明。
- 主要下钻链路（均携带 `parcel` / `farmId` query，关键路径启用 Morph）：
  1. 总览 GIS/地块行 → `resource?parcel=id`（Morph）→ 详情基线/快照。
  2. 总览洞察卡 / 资源台账卡片 → `suitability?parcel=id`（Morph）→ 评估结果与七维度。
  3. 适宜性评估 → `resource?parcel=id`（Morph 回到基线）；→ `/alert`；→ `data?farmId=xxx`。
  4. 告警详情抽屉 → `data?farmId=xxx`（环境曲线定位）；→ `resource?farmId=xxx`（资源台账）。
  5. 数据总览链路卡 → 资源台账 / 环境分析 / 适宜性评估 / 告警看板。
  6. 评估/巡检任务 → 灵动岛或系统管理任务日志 → 回到来源页面。
- 路径状态保留：进入来源页后按 query 自动选中对应地块/农场，避免用户重新查找；返回时保留筛选与分页上下文（组件内部 state + query）。

### 4.4 变更溯源

- 资源台账详情：
  - 显示地块版本 `v{version}`、来源 `source`、更新时间、traceId。
  - 「基线 / 快照」SegmentedControl 切换；快照时间线列出 `snapshotNo / capturedAt / dataVersion / traceId`。
  - 生成快照操作写入新快照并刷新基线（带缓存 `detailCache` 减少重复快照写入），任务进入灵动岛，成功后触发绿色粒子。
- 适宜性评估详情：展示 `assessmentNo / assessmentVersion / resourceDataVersion / snapshotId / triggerType`，通过 `TraceRail` 串起资源快照 → 评估结果 → 回写绑定；历史评估记录可按风险等级筛选、拖拽分页与回看。
- 告警详情：展示命中规则、当前值、阈值、级别、触发时间与处理状态；处理操作后状态、颜色、粒子与任务记录串联更新。

---

## 5. 微服务与页面接入矩阵

| 微服务 | 前端页面 | 核心接口（经网关 :8080） | 复用动效 |
| --- | --- | --- | --- |
| `agri-gateway` | 顶栏/侧栏外壳、数据总览、系统管理 | 路由聚合、健康探测 | Liquid Glass、灵动岛、动态毛玻璃、Morph、视差、粒子、进度、Icon |
| `agri-user` | 登录页 | `POST /api/v1/auth/login` | 液态玻璃登录卡、弹簧入场、图标替换/摇摆、粒子/胶囊通知 |
| `agri-resource` | 资源台账、环境分析、总览快照 | `/parcels`、`/parcels/{id}/baseline`、`/parcels/{id}/snapshots`、`/data/*` | GIS 视差+锚点+回弹、Liquid Glass 筛选条、Morph、DismissPanel 新增面板、分段进度、粒子 |
| `agri-suitability` | 适宜性评估 | `/suitability/assessments`、`/suitability/parcels/{id}/latest`、`/suitability/crops` 等 | Morph 进出、得分环、分段变量进度、锚点跟随、灵动岛批量/单地块任务、Dismiss 历史面板可选 |
| `agri-farm` | 农场地块 | `/farms`、`/farms/{id}/batches`、`/batches` | 卡片弹簧入场、Liquid Glass、批次时间线进度、DismissPanel 新增批次、任务胶囊 |
| `agri-device` | 设备监管、环境分析 | `/devices`、`/devices/{id}/status`、`/devices/{no}/heartbeat` | 图标状态微动画、弹簧网格、Liquid Glass 筛选条、DismissPanel 详情、心跳任务 |
| `agri-alert` | 告警看板、总览告警 mini | `/alerts/records`、`/alerts/records/{id}/handle`、`/alerts/rules`、`/alerts/check` | Liquid Glass 规则卡、DismissPanel 详情抽屉、Icon 摇摆、粒子告警、进度分段、任务巡检 |
| `agri-market` | 农品商城 | `/products`、`/orders`、`/market/summary` | 商品卡片弹簧、数量步进、下单任务、进度与粒子、锚点滑块 |
| 全服务 | 系统管理 / 交互中枢 | 前端本地调度 + 健康探活 | 12 项动效实验室、规范索引、任务日志、健康拓扑 |

---

## 6. 全局无障碍与降级规范

### 6.1 降级矩阵

| 条件 | 数据结构 | 弹簧 | 粒子 | 视差 | 液态玻璃 | 图标 | 毛玻璃 | 锚点 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 正常（intensity=1） | `full` | 按预设物理积分 | 18 / 14 粒 | 全系数 | 全功能 | 4 种动画 | 随滚动 10→22px | 弹簧跟随 |
| 柔和（intensity=0.6） | `reduced` | 阻尼抬高，过冲收敛 | 数量 ×0.6 | 系数 ×0.6 | 形变减弱 | 脉冲/摇摆→呼吸 | 随滚动但更稳 | 弹簧跟随，少过冲 |
| 极简（intensity=0.35） | `reduced` | 近临界阻尼 | 数量 ×0.35（约 6–7 粒） | 系数 ×0.35 | 弱形变 | 脉冲/摇摆→呼吸 | 随滚动 | 快速跟随 |
| 总开关关闭（enabled=false） | `off` | `immediate` 立即落位 | 不生成 | `k=0` | 位移场归 0，保留静态磨砂 | 不播放，替换瞬时完成 | 顶栏固定中等磨砂 | 直接更新 |
| 系统 `prefers-reduced-motion` | `reduced`（默认 0.4） | 首次进入柔和档 | 不生成 | 系数 ≤0.4 | 收敛 | 降级呼吸 | 随滚动 | 弹簧/直接 |
| 降低强度 CSS 曲线 | — | `--spring-ease-*` 阻尼 ≥ 临界×1.02 | — | — | — | CSS 动画降级 | — | — |

### 6.2 操作与语义

- 所有拖拽/手势操作均有按钮/键盘替代：DismissPanel 有关闭按钮/ESC/遮罩；Pager 有上一页/下一页按钮；地图有缩放/复位按钮；RubberScroll 保留原生滚动。
- 焦点可见：`:focus-visible` 使用主色描边；交互元素使用真实 `button` / `a` / `input` / `select`。
- 语义属性：
  - 动效总开关 `role="switch"` + `aria-checked`；
  - 分段控件 `role="tablist"` / `tab` / `aria-selected`；
  - 进度条 `role="progressbar"` + `aria-valuenow/min/max`；
  - 得分环 `role="img"` + 包含分值/单位的 `aria-label`；
  - 灵动岛 `role="region"` + 动态 `aria-label`，胶囊 `aria-expanded`；
  - 面板 `role="dialog"` + `aria-modal="true"`。
- 不以颜色/动画作为唯一信息载体：状态同时具备文案、图标、数值与纹理（地图地块带描边、图案和标签）。
- 入口：顶栏「动效调度」按钮（`MotionPopover`）与「系统管理 / 全局动效调度」均可一键开关、切换强度、切换主题、重置。

### 6.3 性能预算

- 弹簧循环单帧计算 O(1)，每帧最多 1 次 `requestAnimationFrame`；同一元素重复触发时销毁旧弹簧。
- 粒子总量随任务并发线性增长但任务并发受业务限制；DOM 存活 ≤1.25s。
- `backdrop-filter` 仅用于顶栏、侧栏、面板、液态玻璃与 Dismiss 面板；普通文本区域不使用。
- 视差仅操作 SVG 分组与少量 CSS 变量，不重绘地图几何。
- 所有滚动/指针监听为 `passive`（`RubberScroll` 的横向越界 `wheel` 需要 `preventDefault` 除外）。

---

## 7. 验收清单

### 7.1 十二项动效

- [x] 01 液态玻璃：鼠标在卡片/筛选条/抽屉上移动出现边缘流体形变与高光，滚动时模糊/透明变化，深浅主题均正常；动效关闭后形变归零且保留静态磨砂。
- [x] 02 弹簧：系统管理可切换 Snappy / Smooth / Bouncy，调节刚度/阻尼/质量后曲线、ζ 读数、试放圆点立即变化；所有卡片入场/hover 可中断且无固定曲线。
- [x] 03 橡皮筋：系统管理标签条横向拖拽越界有 √ 阻尼拉伸，松手回弹；地图拖拽到边界拉伸并 Bouncy 归位；分页拖动越界/切换正常。
- [x] 04 Morph：总览 → 资源台账、资源台账 → 适宜性、适宜性 → 资源基线均有幽灵卡片形变过渡；目标页自动选中对应地块。
- [x] 05 图标：系统管理可重播呼吸/脉冲/摇摆/替换；顶栏主题图标替换平滑；常驻图标不持续播放；降低强度下脉冲/摇摆降级为呼吸。
- [x] 06 视差：总览/资源/适宜性 GIS 地图移动鼠标时地形、地块、标注、气泡分层错位；关闭视差或动效后静止。
- [x] 07 灵动岛：任意页面触发评估/同步/导出/巡检/下单出现胶囊进度，点击展开面板，完成自动收起；轻提示替代旧 toast；可点击任务回跳。
- [x] 08 手势退场：告警/设备/新增地块/新增批次抽屉可鼠标/触屏拖动，进度联动透明/缩放/模糊/遮罩，未达阈值弹回，达阈值关闭，ESC/遮罩/按钮可用。
- [x] 09 动态毛玻璃：向下滚动顶栏磨砂与透明度逐渐增厚，回到顶部通透；关闭动效后固定中等磨砂。
- [x] 10 锚点跟随：地图选中环与气泡切换地块/数据刷新平滑跟随；分段控件高亮滑块弹簧移动。
- [x] 11 粒子：成功操作出现柔绿粒子、告警/失败出现橙红粒子，短时消散不挡数据；关闭动效/系统减少动效不生成。
- [x] 12 分段变量色彩：任务进度条、得分环、维度条随阶段/数值插值变色；系统管理滑块联动实时可见。

### 7.2 页面与业务

- [x] 登录（`farmer01 / 123456`）→ 总览加载 GIS、统计卡、洞察面板，无控制台错误。
- [x] 总览 / 资源台账 / 适宜性评估 / 农场地块 / 设备监管 / 环境分析 / 告警看板 / 农品商城 / 系统管理 9 个路由均可正常渲染主标题与内容。
- [x] 资源台账：地块筛选/分页/选中、基线/快照切换、新增地块、生成快照、发起适宜性评估。
- [x] 适宜性评估：作物选择、单地块评估/重评、批量评估、历史记录筛选与回看、CSV 导出、作物知识库。
- [x] 告警看板：状态/级别筛选、规则可视化、详情抽屉、阈值巡检、处理告警、跳转环境分析/资源台账。
- [x] 设备监管：筛选、状态切换、心跳上报、详情抽屉。
- [x] 环境分析：指标切换、7 日曲线、实时指标联动、CSV 导出、数据同步。
- [x] 农场地块：农场切换、批次时间线、新增批次。
- [x] 农品商城：商品数量步进、下单、订单列表、热销榜、刷新。
- [x] 系统管理：主题/动效开关、三档强度、预设/参数调节、曲线与试放、12 项规范索引与试用、健康巡检、任务日志、Dismiss 体验。
- [x] 深色 / 浅色双主题切换无文字对比缺失；窄屏响应式布局可用。

---

## 8. 资产索引

| 资产 | 路径 | 说明 |
| --- | --- | --- |
| 弹簧求解器 | `web-vue/src/motion/spring.js` | 预设、积分器、颜色插值、物理 CSS easing |
| 动效调度中心 | `web-vue/src/motion/manager.js` | 全局设置、持久化、指针/滚动能量、CSS 变量 |
| 粒子系统 | `web-vue/src/motion/particles.js` | 成功/告警粒子生成与清理 |
| 同源转场 | `web-vue/src/motion/morph.js` | 转场状态机、落点注册、useMorph |
| 动效指令 | `web-vue/src/motion/directives.js` | `v-spring-reveal` / `v-spring-hover` / `v-morph-target` |
| 规范数据源 | `web-vue/src/motion/spec.js` | 12 项动效结构化规范（与本文档同步） |
| 任务总线 | `web-vue/src/composables/useTasks.js` | 任务生命周期、灵动岛状态、通知、胶囊摘要 |
| 轻提示兼容 | `web-vue/src/composables/useToast.js` | 旧 toast API 统一转发到灵动岛通知 |
| 液态玻璃 | `web-vue/src/components/LiquidGlass.vue` | SVG 位移场 + 动态磨砂容器 |
| 手势退场面板 | `web-vue/src/components/DismissPanel.vue` | 多方向可拖拽关闭面板 |
| 灵动岛 | `web-vue/src/components/TaskIsland.vue` | 胶囊 Morph 任务中心 |
| 同源浮层 | `web-vue/src/components/MorphOverlay.vue` | 幽灵卡片形变渲染 |
| 粒子层 | `web-vue/src/components/ParticleLayer.vue` | 全屏粒子渲染层 |
| 橡皮筋滚动 | `web-vue/src/components/RubberScroll.vue` | 横/纵向越界阻尼 |
| 拖拽分页 | `web-vue/src/components/Pager.vue` | 拖动翻页 + 越界回弹 |
| GIS 地图 | `web-vue/src/components/GisMap.vue` | 分层 SVG、视差、平移缩放回弹、锚点与气泡 |
| 分段控件 | `web-vue/src/components/SegmentedControl.vue` | 弹簧滑块锚点跟随 |
| 变量进度 | `web-vue/src/components/VariableProgress.vue` | 分段变量色彩进度 |
| 得分环 | `web-vue/src/components/ScoreRing.vue` | 变量色彩得分环 |
| 图标 | `web-vue/src/components/Icon.vue` | 内联图标 + 4 种微动画 |
| 动态毛玻璃顶栏 | `web-vue/src/components/AppHeader.vue` + `styles/main.css` | 滚动联动磨砂 |
| 主样式与令牌 | `web-vue/src/styles/main.css` | 双主题令牌、布局、通用组件 |
| 动效样式 | `web-vue/src/styles/motion.css` | 各动效组件样式与降级兜底 |
| 业务视图样式 | `styles/views-dashboard.css` / `views-ops.css` / `views-system.css` | 总览/资源/评估、告警/设备/环境/农场/商城、系统/登录 |
| 规范页面 | `web-vue/src/views/SystemView.vue` | 交互中枢：调度、实验室、规范索引、健康、任务日志 |
| 交互规范文档 | `docs/interaction-system-spec.md` | 本文档 |

---

## 9. 维护约定

1. 新增业务页面必须使用 `PageHead`、`.panel`、`LiquidGlass`、`v-spring-reveal` 与 `trackTask`，不得引入第三方动画库或自定义 `cubic-bezier` 主出场曲线。
2. 新增异步操作必须走 `trackTask` / `notify`，确保灵动岛与任务日志同源追踪。
3. 新增跨服务下钻时，如存在来源卡片与目标容器，使用 `useMorph().go` 并约定统一 morph key（当前地块约定 `parcel-{id}`）。
4. 修改物理参数或阈值时，同步更新 `web-vue/src/motion/spec.js` 与本文档第 3 节。
5. 任何纯装饰动画必须满足「低频、低振幅、可关闭、`prefers-reduced-motion` 可降级」四项约束。
