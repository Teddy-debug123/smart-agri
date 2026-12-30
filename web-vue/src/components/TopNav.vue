<script setup>
/**
 * Oryzo 风格固定悬浮导航 + DawnUI 物理交互
 * - 大写几何无衬线服务入口、细虚线奶油色下划线（Spring smooth 舒展）
 * - 透明基底 → 滚动 Material 动态毛玻璃（--scroll-progress 驱动）
 * - 移动端圆点胶囊 MENU → Liquid Glass 全屏导航，支持橡皮筋拖拽关闭
 */
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue';
import { useRoute } from 'vue-router';
import Icon from './Icon.vue';
import TaskIsland from './TaskIsland.vue';
import UserMenu from './UserMenu.vue';
import { motion, scrollInfo, toggleTheme, createManagedSpring } from '../motion/manager';
import { isLoggedIn, openAuth } from '../composables/useAuth';
import { clamp } from '../motion/spring';

const route = useRoute();

const NAV = [
  { label: '个人中心', path: '/account', icon: 'user' },
  { label: '农场管理', path: '/farm', icon: 'farm' },
  { label: '设备管理', path: '/device', icon: 'device' },
  { label: '数据管理', path: '/data', icon: 'data' },
  { label: '胁迫管理', path: '/stress', icon: 'shield' },
  { label: '预测管理', path: '/forecast', icon: 'cloud' },
  { label: '告警管理', path: '/alert', icon: 'alert' },
  { label: '农品商城', path: '/market', icon: 'market' }
];
const MORE = [
  { label: '数据总览', path: '/overview', icon: 'overview' },
  { label: '资源台账', path: '/resource', icon: 'layers' },
  { label: '适宜性评估', path: '/suitability', icon: 'spark' },
  { label: '区域气象', path: '/meteo', icon: 'cloud' },
  { label: '沙盒推演', path: '/sandbox', icon: 'flask' },
  { label: '购物车', path: '/cart', icon: 'money' },
  { label: '我的订单', path: '/orders', icon: 'box' },
  { label: '系统设置', path: '/system', icon: 'settings' }
];

const menuOpen = ref(false);
const moreOpen = ref(false);
const moreRef = ref(null);
const moreBtnRef = ref(null);
const morePos = ref({ top: 0, left: 0 });
let moreTimer = 0;

const morePanelStyle = computed(() => ({
  top: `${morePos.value.top}px`,
  left: `${morePos.value.left}px`
}));

/** 面板挂在 body 上用 fixed 定位，位置跟着“更多”按钮走 */
function measureMore() {
  const el = moreBtnRef.value;
  if (!el || typeof window === 'undefined') return;
  const r = el.getBoundingClientRect();
  if (!r.width && !r.height) return;
  const width = 330;
  const left = Math.min(Math.max(8, r.left - 8), Math.max(8, window.innerWidth - width - 8));
  morePos.value = { top: Math.round(r.bottom + 10), left: Math.round(left) };
}

function openMore() {
  clearTimeout(moreTimer);
  measureMore();
  moreOpen.value = true;
}
function closeMore() {
  clearTimeout(moreTimer);
  moreTimer = setTimeout(() => {
    moreOpen.value = false;
  }, 180);
}
function toggleMore() {
  clearTimeout(moreTimer);
  if (moreOpen.value) {
    moreOpen.value = false;
  } else {
    openMore();
  }
}
function onWinChange() {
  if (moreOpen.value) measureMore();
}
function onDocPointerDown(e) {
  if (!moreOpen.value) return;
  const el = moreRef.value;
  const panel = document.querySelector('.tn-more-panel');
  if (panel && panel.contains(e.target)) return;
  if (el && !el.contains(e.target)) moreOpen.value = false;
}
const scrolled = computed(() => scrollInfo.progress > 0.03);
const isActive = (path) => route.path === path || route.path.startsWith(path + '/');

watch(
  () => route.path,
  () => {
    menuOpen.value = false;
    moreOpen.value = false;
  }
);

/* ---------------- 顶部导航横向滚动（滚轮 + 拖拽） ---------------- */
const navRef = ref(null);
let navDrag = null;

function onNavWheel(e) {
  const el = navRef.value;
  if (!el || e.ctrlKey) return;
  const max = el.scrollWidth - el.clientWidth;
  if (max <= 1) return;
  const delta = Math.abs(e.deltaX) > Math.abs(e.deltaY) ? e.deltaX : e.deltaY;
  if (!delta) return;
  const next = el.scrollLeft + delta;
  // 已经到头就交给页面滚动，不再拦截
  if ((delta < 0 && el.scrollLeft <= 0) || (delta > 0 && el.scrollLeft >= max - 0.5)) return;
  e.preventDefault();
  el.scrollLeft = next;
}

function onNavPointerDown(e) {
  const el = navRef.value;
  if (!el || e.pointerType === 'touch') return;
  if (el.scrollWidth <= el.clientWidth + 1) return;
  navDrag = { id: e.pointerId, x: e.clientX, start: el.scrollLeft, moved: false };
}

function onNavPointerMove(e) {
  const el = navRef.value;
  if (!navDrag || !el || e.pointerId !== navDrag.id) return;
  const dx = e.clientX - navDrag.x;
  if (!navDrag.moved) {
    if (Math.abs(dx) < 6) return;
    navDrag.moved = true;
    el.classList.add('dragging');
    try {
      el.setPointerCapture(e.pointerId);
    } catch (err) { /* ignore */ }
  }
  e.preventDefault();
  el.scrollLeft = navDrag.start - dx;
}

let navSuppressClick = false;

function onNavPointerUp(e) {
  if (!navDrag || (e && e.pointerId !== navDrag.id)) return;
  const el = navRef.value;
  const moved = navDrag.moved;
  if (el) el.classList.remove('dragging');
  navDrag = null;
  if (moved) {
    navSuppressClick = true;
    setTimeout(() => {
      navSuppressClick = false;
    }, 180);
  }
}

function onNavClickCapture(e) {
  if (!navSuppressClick) return;
  e.stopPropagation();
  e.preventDefault();
}

function bindNav() {
  const el = navRef.value;
  if (!el) return;
  el.addEventListener('wheel', onNavWheel, { passive: false });
  el.addEventListener('pointerdown', onNavPointerDown);
  el.addEventListener('pointermove', onNavPointerMove);
  el.addEventListener('pointerup', onNavPointerUp);
  el.addEventListener('pointercancel', onNavPointerUp);
  el.addEventListener('click', onNavClickCapture, true);
}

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
if (typeof window !== 'undefined') {
  window.addEventListener('keydown', onKey);
  window.addEventListener('pointerdown', onDocPointerDown, true);
  window.addEventListener('resize', onWinChange);
  window.addEventListener('scroll', onWinChange, true);
}

onMounted(bindNav);

onBeforeUnmount(() => {
  if (spring) spring.destroy();
  if (typeof window !== 'undefined') {
    window.removeEventListener('keydown', onKey);
    window.removeEventListener('pointerdown', onDocPointerDown, true);
    window.removeEventListener('resize', onWinChange);
    window.removeEventListener('scroll', onWinChange, true);
  }
  clearTimeout(moreTimer);
  const el = navRef.value;
  if (el) {
    el.removeEventListener('wheel', onNavWheel);
    el.removeEventListener('pointerdown', onNavPointerDown);
    el.removeEventListener('pointermove', onNavPointerMove);
    el.removeEventListener('pointerup', onNavPointerUp);
    el.removeEventListener('pointercancel', onNavPointerUp);
    el.removeEventListener('click', onNavClickCapture, true);
  }
});
</script>

<template>
  <header class="topnav" :class="{ scrolled }">
    <router-link to="/overview" class="tn-brand" aria-label="智慧农业系统首页">
      <span class="tn-mark"><Icon name="leaf" :size="17" anim="breathe" :active="true" /></span>
      <span class="tn-brand-text">智慧农业系统<em>SMART AGRI CLOUD</em></span>
    </router-link>

    <nav ref="navRef" class="tn-links" aria-label="微服务导航">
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

      <div ref="moreRef" class="tn-more">
        <button ref="moreBtnRef" type="button" class="tn-link tn-more-btn" :class="{ on: moreOpen }" :aria-expanded="moreOpen"
          aria-haspopup="true" @click.stop="toggleMore">
          <span>更多</span><Icon name="chevron-down" :size="12" />
        </button>
      </div>
    </nav>

    <!-- 下拉必须挂在 body 上：导航条为了横向滚动带了 overflow，放在里面会被裁掉，看起来就是“点不开” -->
    <Teleport to="body">
      <transition name="drop">
        <div v-if="moreOpen" class="tn-more-panel" :style="morePanelStyle" @mouseenter="openMore" @mouseleave="closeMore">
          <router-link v-for="m in MORE" :key="m.path" :to="m.path" class="tn-more-item" :class="{ on: isActive(m.path) }">
            <Icon :name="m.icon" :size="14" />{{ m.label }}
          </router-link>
        </div>
      </transition>
    </Teleport>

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
