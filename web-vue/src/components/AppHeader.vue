<script setup>
import ServiceStatus from './ServiceStatus.vue';

defineProps({
  user: { type: Object, default: null }
});
const emit = defineEmits(['login', 'logout']);

const model = defineModel({ type: Object, required: true }); // { username, password }
</script>

<template>
  <header class="app-header">
    <div>
      <h1>智慧农业系统 · 微服务控制台</h1>
      <div class="sub">Vue 3 · 7 个服务 · 网关统一入口 8080 · Nacos 注册发现 · OpenFeign 远程调用</div>
    </div>

    <div style="display:flex;align-items:center;gap:14px;flex-wrap:wrap">
      <ServiceStatus />
      <div style="display:flex;gap:6px;align-items:center;font-size:13px">
        <input v-model="model.username" size="9" placeholder="用户名" />
        <input v-model="model.password" size="9" type="password" placeholder="密码" />
        <button @click="emit('login', model)">登录</button>
        <button v-if="user" class="ghost" style="background:transparent;color:#fff;border-color:#fff" @click="emit('logout')">退出</button>
      </div>
    </div>
  </header>

  <div style="max-width:1180px;margin:0 auto;padding:12px 16px 0">
    <div class="hint" v-if="user">
      已登录：{{ user.realName }}（{{ user.farmName || '-' }}）
    </div>
    <div class="hint" v-else>未登录：登录后可查看地块、设备、数据、告警和商城</div>
  </div>
</template>
