import { createRouter, createWebHashHistory } from 'vue-router';

// 用 hash 模式：打包后丢到任意静态服务器（含虚拟机 9090）都能直接刷新，不用配 nginx 回退
const routes = [
  { path: '/', redirect: '/overview' },
  { path: '/overview', name: 'overview', component: () => import('../views/OverviewView.vue'), meta: { title: '概览' } },
  { path: '/farm', name: 'farm', component: () => import('../views/FarmView.vue'), meta: { title: '农场地块' } },
  { path: '/device', name: 'device', component: () => import('../views/DeviceView.vue'), meta: { title: '设备管理' } },
  { path: '/data', name: 'data', component: () => import('../views/DataView.vue'), meta: { title: '环境数据' } },
  { path: '/alert', name: 'alert', component: () => import('../views/AlertView.vue'), meta: { title: '告警中心' } },
  { path: '/market', name: 'market', component: () => import('../views/MarketView.vue'), meta: { title: '农产品商城' } }
];

export const router = createRouter({
  history: createWebHashHistory(),
  routes
});

export const navItems = routes
  .filter((r) => r.meta)
  .map((r) => ({ path: r.path, title: r.meta.title }));
