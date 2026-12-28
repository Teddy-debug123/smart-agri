<script setup>
import { ref, onMounted, watch } from 'vue';
import { useRouter, useRoute } from 'vue-router';
import AppHeader from './components/AppHeader.vue';
import { navItems } from './router';
import { auth, setAuth, clearAuth } from './store/auth';
import { login as apiLogin } from './api';
import { useToast } from './composables/useToast';

const router = useRouter();
const route = useRoute();
const { state: toastState, toast } = useToast();

const form = ref({ username: 'farmer01', password: '123456' });
const user = ref(auth.user);

async function doLogin(payload) {
  try {
    const data = await apiLogin(payload.username, payload.password);
    setAuth(data.token, data.user);
    user.value = data.user;
    toast(`登录成功：${data.user.realName}`);
    const cur = route.fullPath;
    await router.replace('/overview');
    if (cur !== '/overview') router.push(cur);
  } catch (e) {
    // 后端没起来就直接报错提示，页面不会出现任何假数据
    toast('登录失败：' + e.message);
  }
}

function doLogout() {
  clearAuth();
  user.value = null;
  toast('已退出登录');
}

onMounted(async () => {
  if (auth.token && auth.user) {
    user.value = auth.user;
    return;
  }
  await doLogin(form.value);
});

watch(
  () => auth.user,
  (u) => (user.value = u)
);
</script>

<template>
  <AppHeader v-model="form" :user="user" @login="doLogin" @logout="doLogout" />

  <main>
    <nav class="tabs">
      <router-link v-for="n in navItems" :key="n.path" :to="n.path">{{ n.title }}</router-link>
    </nav>

    <router-view v-slot="{ Component }">
      <component :is="Component" :user="user" />
    </router-view>
  </main>

  <div class="toast" :class="{ show: toastState.visible }">{{ toastState.message }}</div>
</template>
