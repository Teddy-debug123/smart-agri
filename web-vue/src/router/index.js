import { createRouter, createWebHashHistory } from 'vue-router';

// hash 模式：打包后丢到任意静态服务器（含 9090）都能直接刷新，不用配 nginx 回退
const routes = [
  {
    path: '/',
    name: 'landing',
    component: () => import('../views/LandingView.vue'),
    // 独立登录着陆页：独占滚动翻页叙事，使用裸布局（无主控台导航与容器）
    meta: { title: '登录', public: true, layout: 'bare' }
  },
  {
    path: '/account',
    name: 'account',
    component: () => import('../views/AccountView.vue'),
    meta: { title: '个人中心', service: 'agri-user', icon: 'user', group: '账号体系', zone: '账号' }
  },
  {
    path: '/overview',
    name: 'overview',
    component: () => import('../views/OverviewView.vue'),
    meta: { title: '数据总览', service: 'agri-gateway', icon: 'overview', group: '监测总览', zone: '总览' }
  },
  {
    path: '/resource',
    name: 'resource',
    component: () => import('../views/ResourceView.vue'),
    meta: { title: '资源台账', service: 'agri-resource', icon: 'layers', group: '资源与评估', zone: '资源' }
  },
  {
    path: '/suitability',
    name: 'suitability',
    component: () => import('../views/SuitabilityView.vue'),
    meta: { title: '适宜性评估', service: 'agri-suitability', icon: 'spark', group: '资源与评估', zone: '评估' }
  },
  {
    path: '/farm',
    name: 'farm',
    component: () => import('../views/FarmView.vue'),
    meta: { title: '农场地块', service: 'agri-farm', icon: 'farm', group: '资源与评估', zone: '基地' }
  },
  {
    path: '/device',
    name: 'device',
    component: () => import('../views/DeviceView.vue'),
    meta: { title: '设备监管', service: 'agri-device', icon: 'device', group: '监测与分析', zone: '设备' }
  },
  {
    path: '/data',
    name: 'data',
    component: () => import('../views/DataView.vue'),
    meta: { title: '环境数据', service: 'agri-stress', icon: 'data', group: '监测与分析', zone: '环境' }
  },
  {
    path: '/meteo',
    name: 'meteo',
    component: () => import('../views/MeteoView.vue'),
    meta: { title: '区域气象', service: 'agri-meteo', icon: 'cloud', group: '监测与分析', zone: '气象' }
  },
  {
    path: '/stress',
    name: 'stress',
    component: () => import('../views/StressView.vue'),
    meta: { title: '胁迫诊断', service: 'agri-stress', icon: 'shield', group: '监测与分析', zone: '胁迫' }
  },
  {
    path: '/forecast',
    name: 'forecast',
    component: () => import('../views/ForecastView.vue'),
    meta: { title: '环境推演', service: 'agri-env-forecast', icon: 'cloud', group: '监测与分析', zone: '推演' }
  },
  {
    path: '/sandbox',
    name: 'sandbox',
    component: () => import('../views/SandboxView.vue'),
    meta: { title: '沙盒推演', service: 'agri-env-forecast', icon: 'cloud', group: '监测与分析', zone: '推演' }
  },
  {
    path: '/alert',
    name: 'alert',
    component: () => import('../views/AlertView.vue'),
    meta: { title: '告警看板', service: 'agri-alert', icon: 'alert', group: '监测与分析', zone: '告警' }
  },
  {
    path: '/market',
    name: 'market',
    component: () => import('../views/MarketView.vue'),
    meta: { title: '农品商城', service: 'agri-market', icon: 'market', group: '经营与系统', zone: '商城' }
  },
  {
    path: '/cart',
    name: 'cart',
    component: () => import('../views/CartView.vue'),
    meta: { title: '购物车', service: 'agri-market', icon: 'market', group: '经营与系统', zone: '商城' }
  },
  {
    path: '/orders',
    name: 'orders',
    component: () => import('../views/OrdersView.vue'),
    meta: { title: '我的订单', service: 'agri-market', icon: 'box', group: '经营与系统', zone: '商城' }
  },
  {
    path: '/system',
    name: 'system',
    component: () => import('../views/SystemView.vue'),
    meta: { title: '系统管理', service: 'agri-gateway', icon: 'settings', group: '经营与系统', zone: '系统' }
  }
];

export const router = createRouter({
  history: createWebHashHistory(),
  routes,
  scrollBehavior(to, from, savedPosition) {
    if (savedPosition) return savedPosition;
    return { top: 0 };
  }
});

// 游客可浏览全部只读页面；诊断、推演、设备下发等写操作由 ensureAuth 与网关双重拦截
router.beforeEach(() => true);

router.afterEach((to) => {
  if (typeof document !== 'undefined') {
    document.title = `${to.meta?.title || '控制台'} · 智慧农业数字底座`;
  }
});

export const navItems = routes
  .filter((r) => r.meta && !r.meta.public)
  .map((r) => ({
    path: r.path,
    title: r.meta.title,
    icon: r.meta.icon,
    group: r.meta.group,
    service: r.meta.service
  }));
