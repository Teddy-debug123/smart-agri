<script setup>
// 顶部 6 个服务状态灯：状态来自统一的后端健康检查（composables/useBackendHealth）
import { onMounted, onUnmounted } from 'vue';
import { checks, health, startHealthLoop } from '../composables/useBackendHealth';

let stop = null;

onMounted(() => {
  stop = startHealthLoop(30000);
});

onUnmounted(() => stop && stop());

const stateOf = (name) => (health.down.includes(name) ? false : true);
</script>

<template>
  <div class="status">
    <span
      v-for="c in checks"
      :key="c.name"
      class="dot"
      :class="{ up: health.checked && stateOf(c.name), down: health.checked && !stateOf(c.name) }"
    >
      <i></i>{{ c.name }}
    </span>
  </div>
</template>
