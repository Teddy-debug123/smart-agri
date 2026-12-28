<script setup>
/**
 * 迷你趋势线：实况卡片内的最近 1h 微趋势
 */
import { computed } from 'vue';

const props = defineProps({
  points: { type: Array, default: () => [] },
  color: { type: String, default: 'var(--brand)' },
  width: { type: Number, default: 104 },
  height: { type: Number, default: 26 }
});

const path = computed(() => {
  const list = (props.points || []).filter((v) => Number.isFinite(Number(v)));
  if (list.length < 2) return '';
  const nums = list.map(Number);
  const min = Math.min(...nums);
  const max = Math.max(...nums);
  const span = max - min || 1;
  const stepX = props.width / (nums.length - 1);
  return nums
    .map((v, i) => {
      const x = i * stepX;
      const y = props.height - 3 - ((v - min) / span) * (props.height - 6);
      return `${i === 0 ? 'M' : 'L'}${x.toFixed(1)},${y.toFixed(1)}`;
    })
    .join(' ');
});

const end = computed(() => {
  const list = (props.points || []).filter((v) => Number.isFinite(Number(v)));
  if (list.length < 2) return null;
  const nums = list.map(Number);
  const min = Math.min(...nums);
  const max = Math.max(...nums);
  const span = max - min || 1;
  return {
    x: props.width,
    y: props.height - 3 - ((nums[nums.length - 1] - min) / span) * (props.height - 6)
  };
});
</script>

<template>
  <svg :viewBox="`0 0 ${width} ${height}`" class="sparkline" :style="{ height: height + 'px' }" aria-hidden="true">
    <path v-if="path" :d="path" fill="none" :stroke="color" stroke-width="1.6" stroke-linecap="round" />
    <circle v-if="end" :cx="end.x" :cy="end.y" r="2.2" :fill="color" />
  </svg>
</template>

<style scoped>
.sparkline {
  display: block;
  width: 100%;
  overflow: visible;
}
</style>
