<script setup>
// 通用状态标签：在线/离线、告警级别、处理状态
const props = defineProps({
  type: { type: String, default: 'plain' }, // plain | online | offline | level | status
  level: { type: Number, default: 1 },
  status: { type: Number, default: 0 }
});

const levelText = { 1: '提示', 2: '警告', 3: '严重' };
</script>

<template>
  <span v-if="type === 'online'" class="tag">在线</span>
  <span v-else-if="type === 'offline'" class="tag gray">离线</span>
  <span v-else-if="type === 'level'" class="tag" :class="{ warn: level === 2, danger: level === 3 }">
    {{ levelText[level] || '提示' }}
  </span>
  <span v-else-if="type === 'status'" class="tag" :class="{ warn: status === 0, gray: status === 1 }">
    {{ status === 0 ? '未处理' : '已处理' }}
  </span>
  <span v-else class="tag"><slot>—</slot></span>
</template>
