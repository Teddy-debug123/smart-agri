import { createRouter, createWebHashHistory } from 'vue-router';
import { auth } from '../store/auth';

// 用 hash 模式：打包后丢到任意静态服务器（含虚拟机 9090）都能直接刷新，不用配 nginx 回退
// 标题沿用大疆智农平台的叫法：数据总览 / 农业地图 / 实时监管 / 环境分析 / 作业监管 / 农品商城
const routes = [
  { path: '/', redirect: '/overview' },
  { path: '/login', name: 'login', component: () => import('../views/LoginView.vue'), meta: { title: '登录', public: true } },
  { path: '/overview', name: 'overview', component: () => import('../views/OverviewView.vue'), meta: { title: '数据总览' } },
  { path: '/farm', name: 'farm', component: () => import('../views/FarmView.vue'), meta: { title: '农业地图' } },
  { path: '/device', name: 'device', component: () => import('../views/DeviceView.vue'), meta: { title: '实时监管' } },
  { path: '/data', name: 'data', component: () => import('../views/DataView.vue'), meta: { title: '环境分析' } },
  { path: '/alert', name: 'alert', component: () => import('../views/AlertView.vue'), meta: { title: '作业监管' } },
  { path: '/market', name: 'market', component: () => import('../views/MarketView.vue'), meta: { title: '农品商城' } },
  { path: '/cart', name: 'cart', component: () => import('../views/CartView.vue'), meta: { title: '购物车' } },
  { path: '/orders', name: 'orders', component: () => import('../views/OrdersView.vue'), meta: { title: '我的订单' } }
];

export const router = createRouter({
  history: createWebHashHistory(),
  routes
});

// 没登录就一律回登录页；已登录再访问登录页就直接进概览
router.beforeEach((to) => {
  const logged = !!(auth.token && auth.user);
  if (!logged && !to.meta.public) return { path: '/login' };
  if (logged && to.path === '/login') return { path: '/overview' };
  return true;
});

export const navItems = routes
  .filter((r) => r.meta && !r.meta.public)
  .map((r) => ({ path: r.path, title: r.meta.title }));
