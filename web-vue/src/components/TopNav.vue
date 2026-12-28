<script setup>
/**
 * Oryzo 风格固定悬浮导航 + DawnUI 物理交互
 * - 大写几何无衬线服务入口、细虚线奶油色下划线（Spring smooth 舒展）
 * - 透明基底 → 滚动 Material 动态毛玻璃（--scroll-progress 驱动）
 * - 移动端圆点胶囊 MENU → Liquid Glass 全屏导航，支持橡皮筋拖拽关闭
 */
import { computed, onBeforeUnmount, ref, watch } from 'vue';
import { useRoute } from 'vue-router';
import Icon from './Icon.vue';
import TaskIsland from './TaskIsland.vue';
import UserMenu from './UserMenu.vue';
import { motion, scrollInfo, toggleTheme, createManagedSpring } from '../motion/manager';
import { isLoggedIn, openAuth } from '../composables/useAuth';
import { clamp } from '../motion/spring';

const route = useRoute();

const NAV = [
  { label: 'AGRI-USER', path: '/account', icon: 'user' },
  { label: 'AGRI-FARM', path: '/farm', icon: 'farm' },
  { label: 'AGRI-DEVICE', path: '/device', icon: 'device' },
  { label: 'AGRI-DATA', path: '/data', icon: 'data' },
  { label: 'AGRI-STRESS', path: '/stress', icon: 'shield' },
  { label: 'AGRI-ENV-FORECAST', path: '/forecast', icon: 'cloud' },
  { label: 'AGRI-ALERT', path: '/alert', icon: 'alert' },
  { label: 'AGRI-MARKET', path: '/market', icon: 'market' }
];
const MORE = [
  { label: '数据总览', path: '/overview', icon: 'overview' },
  { label: '资源台账', path: '/resource', icon: 'layers' },
  { label: '适宜性评估', path: '/suitability', icon: 'spark' },
  { label: '系统设置', path: '/system', icon: 'settings' }
];

const menuOpen = ref(false);
const moreOpen = ref(false);
const scrolled = computed(() => scrollInfo.progress > 0.03);
const isActive = (path) => route.path === path || route.path.startsWith(path + '/');

watch(
  () => route.path,
  () => {
    menuOpen.value = false;
    moreOpen.value = false;
  }
);

/* ---------------- 全屏导航橡皮筋拖拽关闭 ---------------- */
const dragY = ref(0);
const dragging = ref(false);
let drag = null;
let spring = null;

function onDown(e) {
  if (e.target.closest('a,button')) return;
  drag = { id: e.pointerId, startY: e.clientY, lastY: 0, lastT: performance.now(), velocity: 0, started: false };
}
function onMove(e) {
  if (!drag || e.pointerId !== drag.id) return;
  const dy = e.clientY - drag.startY;
  if (!drag.started) {
    if (Math.abs(dy) < 8) return;
    drag.started = true;
    dragging.value = true;
    if (spring) {
      spring.destroy();
      spring = null;
    }
    try {
      e.currentTarget.setPointerCapture(e.pointerId);
    } catch (err) { /* ignore */ }
  }
  e.preventDefault();
  // 向上拖拽橡皮筋阻尼，向下跟手
  const offset = dy < 0 ? Math.max(-30, dy * 0.18) : Math.min(window.innerHeight, dy);
  const now = performance.now();
  const dt = Math.max(8, now - drag.lastT);
  drag.velocity = (offset - drag.lastY) / dt;
  drag.lastY = offset;
  drag.lastT = now;
  dragY.value = offset;
}
function onUp(e) {
  if (!drag || (e && e.pointerId !== drag.id)) return;
  const info = drag;
  drag = null;
  if (!info.started) return;
  dragging.value = false;
  const progress = clamp(dragY.value / (window.innerHeight || 800), 0, 1);
  if (progress > 0.22 || info.velocity > 0.5) {
    menuOpen.value = false;
    dragY.value = 0;
    return;
  }
  spring = createManagedSpring({
    from: dragY.value,
    to: 0,
    preset: 'bouncy',
    onUpdate: (v) => {
      dragY.value = v;
    }
  });
}
const overlayStyle = computed(() => {
  const p = clamp(dragY.value / (window.innerHeight || 800), 0, 1);
  return {
    transform: `translate3d(0, ${dragY.value.toFixed(1)}px, 0)`,
    opacity: String(clamp(1 - p * 0.9, 0, 1))
  };
});

function onKey(e) {
  if (e.key === 'Escape') {
    menuOpen.value = false;
    moreOpen.value = false;
  }
}
if (typeof window !== 'undefined') window.addEventListener('keydown', onKey);

onBeforeUnmount(() => {
  if (spring) spring.destroy();
  if (typeof window !== 'undefined') window.removeEventListener('keydown', onKey);
});
</script>

<template>
  <header class="topnav" :class="{ scrolled }">
    <router-link to="/overview" class="tn-brand" aria-label="智慧农业系统首页">
      <span class="tn-mark"><Icon name="leaf" :size="17" anim="breathe" :active="true" /></span>
      <span class="tn-brand-text">智慧农业系统<em>SMART AGRI CLOUD</em></span>
    </router-link>

    <nav class="tn-links" aria-label="微服务导航">
      <router-link
        v-for="item in NAV"
        :key="item.path"
        :to="item.path"
        class="tn-link"
        :class="{ on: isActive(item.path) }"
        :aria-current="isActive(item.path) ? 'page' : undefined"
      >
        <Icon :name="item.icon" :size="13" anim="breathe" :active="isActive(item.path)" class="tn-link-ico" />
        <span>{{ item.label }}</span>
      </router-link>

      <div class="tn-more" @mouseleave="moreOpen = false">
        <button type="button" class="tn-link tn-more-btn" :class="{ on: moreOpen }" @click="moreOpen = !moreOpen">
          <span>MORE</span><Icon name="chevron-down" :size="12" />
        </button>
        <transition name="drop">
          <div v-if="moreOpen" class="tn-more-panel">
            <router-link v-for="m in MORE" :key="m.path" :to="m.path" class="tn-more-item" :class="{ on: isActive(m.path) }">
              <Icon :name="m.icon" :size="14" />{{ m.label }}
            </router-link>
          </div>
        </transition>
      </div>
    </nav>

    <div class="tn-right">
      <TaskIsland />
      <button
        type="button"
        class="tn-icon-btn"
        :title="motion.theme === 'dark' ? '切换浅色主题' : '切换深色主题'"
        aria-label="切换深浅主题"
        @click="toggleTheme"
      >
        <Icon :name="motion.theme === 'dark' ? 'sun' : 'moon'" :size="15" anim="replace" hover />
      </button>

      <template v-if="!isLoggedIn">
        <div class="tn-auth">
          <button type="button" class="tn-capsule" @click="openAuth('login')">登录</button>
          <button type="button" class="tn-capsule accent" @click="openAuth('register')">注册</button>
        </div>
      </template>
      <UserMenu v-else />

      <button type="button" class="tn-menu-pill" aria-label="打开导航菜单" @click="menuOpen = true">
        <i></i><i></i><i></i><span>MENU</span>
      </button>
    </div>
  </header>

  <!-- 移动端 Liquid Glass 全屏导航 -->
  <Teleport to="body">
    <transition name="nav-fade">
      <div
        v-if="menuOpen"
        class="tn-overlay"
        :style="overlayStyle"
        @pointerdown="onDown"
        @pointermove="onMove"
        @pointerup="onUp"
        @pointercancel="onUp"
      >
        <div class="tn-overlay-grab" aria-hidden="true"><i></i></div>
        <div class="tn-overlay-head">
          <span>智慧农业系统</span>
          <button type="button" class="tn-icon-btn" aria-label="关闭菜单" @click="menuOpen = false">
            <Icon name="close" :size="18" />
          </button>
        </div>
        <nav class="tn-overlay-links" aria-label="移动端导航">
          <router-link v-for="item in NAV" :key="item.path" :to="item.path" :class="{ on: isActive(item.path) }">
            {{ item.label }}
          </router-link>
        </nav>
        <div class="tn-overlay-more">
          <router-link v-for="m in MORE" :key="m.path" :to="m.path">
            <Icon :name="m.icon" :size="14" />{{ m.label }}
          </router-link>
        </div>
        <div v-if="!isLoggedIn" class="tn-overlay-auth">
          <button type="button" class="tn-capsule" @click="menuOpen = false; openAuth('login')">登录</button>
          <button type="button" class="tn-capsule accent" @click="menuOpen = false; openAuth('register')">注册</button>
        </div>
        <p class="tn-overlay-tip">向下拖拽可关闭 · DawnUI Rubber-band</p>
      </div>
    </transition>
  </Teleport>
</template>
