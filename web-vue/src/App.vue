<script setup>
import { computed, ref, watch } from 'vue';
import { useRouter, useRoute } from 'vue-router';
import AppHeader from './components/AppHeader.vue';
import SideNav from './components/SideNav.vue';
import { auth, clearAuth } from './store/auth';
import { useToast } from './composables/useToast';

const router = useRouter();
const route = useRoute();
const { state: toastState, toast } = useToast();

const user = ref(auth.user);
const isLoginPage = computed(() => route.path === '/login');

function doLogout() {
  clearAuth();
  user.value = null;
  toast('已退出登录');
  router.replace('/login');
}

watch(
  () => auth.user,
  (u) => (user.value = u)
);
</script>

<template>
  <!-- 登录页：整屏单页，不显示侧栏和顶栏 -->
  <router-view v-if="isLoginPage" />

  <div v-else class="app-shell">
    <SideNav />

    <div class="app-main">
      <AppHeader :user="user" @logout="doLogout" />

      <main>
        <router-view v-slot="{ Component }">
          <transition name="page" mode="out-in">
            <component :is="Component" :user="user" />
          </transition>
        </router-view>
      </main>
    </div>
  </div>

  <div class="toast" :class="{ show: toastState.visible }">{{ toastState.message }}</div>
</template>
