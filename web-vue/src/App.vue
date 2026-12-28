<script setup>
/**
 * 应用外壳
 * - 着陆页（meta.layout = 'bare'）：不渲染主控台导航与环境底色，独占滚动翻页叙事
 * - 主控台：oryzo 悬浮导航 + 页面弹簧转场，仅保留控件级局部动画
 */
import { computed } from 'vue';
import { useRoute } from 'vue-router';
import TopNav from './components/TopNav.vue';
import AuthPanel from './components/AuthPanel.vue';
import ParticleLayer from './components/ParticleLayer.vue';
import MorphOverlay from './components/MorphOverlay.vue';
import { auth } from './store/auth';

const route = useRoute();
const bare = computed(() => route.meta?.layout === 'bare');
</script>

<template>
  <!-- 独立着陆页：完全隔离的裸布局 -->
  <div v-if="bare" class="bare-shell">
    <router-view v-slot="{ Component, route: r }">
      <component :is="Component" :key="r.path" />
    </router-view>
  </div>

  <div v-else class="app-shell">
    <div class="ambient-bg" aria-hidden="true">
      <i class="orb orb-a"></i>
      <i class="orb orb-b"></i>
      <i class="grid-glow"></i>
    </div>

    <TopNav />

    <div class="app-main">
      <main>
        <router-view v-slot="{ Component, route: r }">
          <transition name="page-spring" mode="out-in">
            <component :is="Component" :key="r.path" :user="auth.user" />
          </transition>
        </router-view>
      </main>
    </div>
  </div>

  <!-- 全局登录 / 注册 / 找回密码 / 微信扫码浮层 -->
  <AuthPanel />
  <ParticleLayer />
  <MorphOverlay />
</template>
