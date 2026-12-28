<script setup>
import { ref, onMounted, onUnmounted, watch } from 'vue';
import Icon from './Icon.vue';

const props = defineProps({
  label: { type: String, required: true },
  value: { type: [String, Number], default: '-' },
  unit: { type: String, default: '' },
  icon: { type: String, default: 'overview' },
  tone: { type: String, default: 'green' } // green | blue | amber | rose
});

// 数字滚动：纯数字才做动画，"-"、"5 / 9" 这类原样显示
const display = ref(props.value);
let raf = 0;

const isNumeric = (v) => typeof v === 'number' || (typeof v === 'string' && /^-?\d+(\.\d+)?$/.test(v));

function stop() {
  if (raf) cancelAnimationFrame(raf);
  raf = 0;
}

function rolling() {
  stop();
  const target = props.value;
  if (!isNumeric(target)) {
    display.value = target;
    return;
  }

  const to = Number(target);
  const decimals = String(target).split('.')[1]?.length || 0;
  const duration = 720;
  const startedAt = performance.now();

  const step = (now) => {
    const p = Math.min(1, (now - startedAt) / duration);
    const eased = 1 - Math.pow(1 - p, 3);
    display.value = (to * eased).toFixed(decimals);
    raf = p < 1 ? requestAnimationFrame(step) : 0;
  };

  display.value = (0).toFixed(decimals);
  raf = requestAnimationFrame(step);
}

onMounted(rolling);
onUnmounted(stop);
watch(() => props.value, rolling);
</script>

<template>
  <div class="card" :class="`tone-${tone}`">
    <span class="ico"><Icon :name="icon" :size="18" /></span>
    <div class="k">{{ label }}</div>
    <div class="v">{{ display }}<small v-if="unit">{{ unit }}</small></div>
  </div>
</template>
