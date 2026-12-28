<script setup>
// 通用状态标签：在线/离线、告警级别、处理状态
const props = defineProps({
  type: { type: String, default: 'plain' }, // plain | online | offline | level | status | risk
  level: { type: [Number, String], default: 1 },
  status: { type: Number, default: 0 },
  value: { type: String, default: '' }
});

const levelText = { 1: '提示', 2: '警告', 3: '严重' };
const riskText = { LOW: '低风险', MEDIUM: '中风险', HIGH: '高风险', CRITICAL: '严重风险' };
</script>

<template>
  <span v-if="type === 'online'" class="tag online"><i class="tag-dot"></i>在线</span>
  <span v-else-if="type === 'offline'" class="tag gray"><i class="tag-dot"></i>离线</span>
  <span v-else-if="type === 'level'" class="tag" :class="{ info: Number(level) === 1, warn: Number(level) === 2, danger: Number(level) === 3 }">
    <i class="tag-dot"></i>{{ levelText[level] || '提示' }}
  </span>
  <span v-else-if="type === 'status'" class="tag" :class="{ warn: status === 0, gray: status === 1 }">
    <i class="tag-dot"></i>{{ status === 0 ? '未处理' : '已处理' }}
  </span>
  <span
    v-else-if="type === 'risk'"
    class="tag"
    :class="{ danger: value === 'HIGH' || value === 'CRITICAL', warn: value === 'MEDIUM' }"
  >
    <i class="tag-dot"></i>{{ riskText[value] || value || '低风险' }}
  </span>
  <span v-else class="tag"><slot>—</slot></span>
</template>
