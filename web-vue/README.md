# 智慧农业控制台 —— Vue 3 版前端

原来的单文件 `web/index.html` 已经改造成标准 Vue 3 工程（Vue 3 + Vue Router + Vite），
页面拆成视图与组件，接口调用抽到 `src/api`，样式集中在 `src/styles`。

## 目录结构

```
web-vue/
├── index.html                 # 入口 HTML（只有一个 #app 挂载点）
├── package.json
├── vite.config.js
└── src/
    ├── main.js                # 创建应用、挂载路由与全局样式
    ├── App.vue                # 顶层布局：顶栏 + 导航 + router-view + 全局提示
    ├── config.js              # 后端网关地址（唯一需要改的地方）
    ├── api/
    │   ├── http.js            # fetch 封装：自动带 JWT、自动剥 R<T>、统一抛错
    │   └── index.js           # 各微服务接口（user/farm/device/data/alert/market）
    ├── store/
    │   └── auth.js            # 登录态（reactive + localStorage 持久化）
    ├── router/
    │   └── index.js           # hash 路由，6 个页面
    ├── composables/
    │   └── useToast.js        # 全局轻提示
    ├── styles/
    │   └── main.css           # 全局样式（沿用原控制台配色）
    ├── components/
    │   ├── AppHeader.vue      # 顶栏：标题、登录框、服务状态灯
    │   ├── ServiceStatus.vue  # 6 个服务状态灯（30 秒轮询）
    │   ├── StatCard.vue       # 指标卡
    │   ├── StatusTag.vue      # 在线/离线、告警级别、处理状态标签
    │   └── LineChart.vue      # canvas 折线图（近 7 日日均值）
    └── views/
        ├── OverviewView.vue   # 概览
        ├── FarmView.vue       # 农场地块 + 种植批次
        ├── DeviceView.vue     # 设备管理（可切换在线/离线）
        ├── DataView.vue       # 实时数据 + 折线图 + 指标统计
        ├── AlertView.vue      # 阈值规则 + 告警记录 + 规则巡检
        └── MarketView.vue     # 农产品下单 + 我的订单 + 热销
```

## 启动

```powershell
cd D:\SpringCloud\smart-agri\web-vue
npm install          # 第一次
npm run dev          # http://localhost:5173
```

VSCode 打开 `web-vue` 文件夹，终端里执行同样命令即可；也支持
`Ctrl+Shift+P → Tasks: Run Task → 前端: 启动开发服务器`。

## 后端地址

`src/config.js`：

- 开发服务器（端口 5173）默认连虚拟机网关 `http://192.168.228.128:8080`
- 打包后部署到虚拟机 9090 时，自动用当前页面的主机名 + 8080
- 想强制指定，在项目根目录建 `.env.local`：`VITE_API_BASE=http://192.168.228.128:8080`

## 打包与部署

```powershell
npm run build        # 产物 dist/（index.html + assets/）
```

把 `dist` 里的内容覆盖到虚拟机 `/opt/smart-agri/web/` 即可，9090 直接变成 Vue 版。
路由用的是 hash 模式（地址带 `#/data`），静态服务器不用配 history 回退。

```bash
# 虚拟机侧
bash /opt/smart-agri/scripts/start-web.sh
```

## 已实测

| 场景 | 结果 |
| --- | --- |
| `npm run dev` → http://localhost:5173 | 页面渲染、自动登录 farmer01、6 个服务状态灯全绿 |
| 概览 | 地块 4、设备 8/9、未处理告警 3、销售额 459.40 元 |
| 环境数据 | 最新 4 条（温度 36.6℃ 等）、7 日折线图正常绘制 |
| 农产品商城 | 8 个商品、下单与订单列表正常 |
| 部署到虚拟机 9090 | 同一套 Vue 产物正常加载并取到数据 |

截图见 `screenshots/` 目录。
