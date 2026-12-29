<script setup>
/**
 * 轻量内联图标 + SF Symbol 风格微动画
 * anim: '' | 'breathe' | 'pulse' | 'wobble' | 'replace'
 * 动画仅在 active 变化 / name 替换 / trigger 变化 / hover 时单次播放，常驻界面不会持续晃动。
 */
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue';

const props = defineProps({
  name: { type: String, required: true },
  size: { type: [Number, String], default: 18 },
  strokeWidth: { type: [Number, String], default: 1.7 },
  anim: { type: String, default: '' },
  active: { type: Boolean, default: false },
  trigger: { type: [Number, String], default: 0 },
  hover: { type: Boolean, default: false }
});

const paths = {
  overview:
    '<rect x="3" y="3" width="7" height="7" rx="2"/><rect x="14" y="3" width="7" height="7" rx="2"/><rect x="3" y="14" width="7" height="7" rx="2"/><rect x="14" y="14" width="7" height="7" rx="2"/>',
  farm:
    '<path d="M12 21v-7"/><path d="M12 14c0-3.3-2.7-6-6-6 0 3.3 2.7 6 6 6z"/><path d="M12 14c0-3.9 3.1-7 7-7 0 3.9-3.1 7-7 7z"/><path d="M5 21h14"/>',
  layers:
    '<path d="M12 3l9 5-9 5-9-5 9-5z"/><path d="M3 13l9 5 9-5"/><path d="M3 17.5l9 5 9-5"/>',
  spark:
    '<path d="M12 2.8l2.2 5.7 5.8 2.3-5.8 2.2L12 18.8l-2.2-5.8L4 10.8l5.8-2.3L12 2.8z"/><path d="M19 16.5l.8 2 2 .8-2 .8-.8 2-.8-2-2-.8 2-.8.8-2z"/>',
  device:
    '<rect x="5" y="5" width="14" height="14" rx="3"/><rect x="9" y="9" width="6" height="6" rx="1.5"/><path d="M9 2v3M15 2v3M9 19v3M15 19v3M2 9h3M2 15h3M19 9h3M19 15h3"/>',
  data:
    '<path d="M4 4v16h16"/><path d="M7.5 15.5l3.5-4.5 3 3 4.5-6"/>',
  alert:
    '<path d="M18 8a6 6 0 10-12 0c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.7 21a2 2 0 01-3.4 0"/>',
  market:
    '<circle cx="9" cy="20" r="1.4"/><circle cx="18" cy="20" r="1.4"/><path d="M2 3h3l2.6 12.4a2 2 0 002 1.6h8.8a2 2 0 002-1.6L22 7H6"/>',
  settings:
    '<circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.7 1.7 0 00.3 1.9l.1.1a2 2 0 11-2.8 2.8l-.1-.1a1.7 1.7 0 00-1.9-.3 1.7 1.7 0 00-1 1.5V21a2 2 0 11-4 0v-.1a1.7 1.7 0 00-1.1-1.6 1.7 1.7 0 00-1.9.3l-.1.1a2 2 0 11-2.8-2.8l.1-.1a1.7 1.7 0 00.3-1.9 1.7 1.7 0 00-1.5-1H3a2 2 0 110-4h.1a1.7 1.7 0 001.6-1.1 1.7 1.7 0 00-.3-1.9l-.1-.1a2 2 0 112.8-2.8l.1.1a1.7 1.7 0 001.9.3h.1a1.7 1.7 0 001-1.5V3a2 2 0 114 0v.1a1.7 1.7 0 001 1.5h.1a1.7 1.7 0 001.9-.3l.1-.1a2 2 0 112.8 2.8l-.1.1a1.7 1.7 0 00-.3 1.9v.1a1.7 1.7 0 001.5 1H21a2 2 0 110 4h-.1a1.7 1.7 0 00-1.5 1z"/>',
  logout:
    '<path d="M9 21H5a2 2 0 01-2-2V5a2 2 0 012-2h4"/><path d="M16 17l5-5-5-5"/><path d="M21 12H9"/>',
  money:
    '<path d="M12 2v20"/><path d="M17 6H9.5a3 3 0 000 6h5a3 3 0 010 6H6.5"/>',
  box:
    '<path d="M21 16V8.5L12 3.5 3 8.5V16l9 5 9-5z"/><path d="M3.4 8.2L12 12.8l8.6-4.6"/><path d="M12 12.8V21"/>',
  clock:
    '<circle cx="12" cy="12" r="9"/><path d="M12 7.5V12l3.2 2"/>',
  user:
    '<circle cx="12" cy="8" r="3.6"/><path d="M4.5 20a7.5 7.5 0 0115 0"/>',
  leaf:
    '<path d="M20 4c-8 0-13 4-13 10 0 2 .7 3.7 2 5"/><path d="M9 19c6 0 11-4 11-11 0-1.4-.2-2.7-.6-4"/>',
  sun:
    '<circle cx="12" cy="12" r="4"/><path d="M12 2v2.2M12 19.8V22M4.9 4.9l1.6 1.6M17.5 17.5l1.6 1.6M2 12h2.2M19.8 12H22M4.9 19.1l1.6-1.6M17.5 6.5l1.6-1.6"/>',
  moon:
    '<path d="M20.5 14.2A8.5 8.5 0 019.8 3.5a8.5 8.5 0 1010.7 10.7z"/>',
  motion:
    '<path d="M3 8c3-3 5 3 8 0s5 3 10 0"/><path d="M3 13c3-3 5 3 8 0s5 3 10 0"/><path d="M3 18c3-3 5 3 8 0s5 3 10 0"/>',
  close: '<path d="M6 6l12 12M18 6L6 18"/>',
  search: '<circle cx="10.8" cy="10.8" r="6.6"/><path d="M16 16l5 5"/>',
  filter: '<path d="M3 5h18l-7 8.2V19l-4 2v-7.8L3 5z"/>',
  plus: '<path d="M12 5v14M5 12h14"/>',
  minus: '<path d="M5 12h14"/>',
  download: '<path d="M12 3v12"/><path d="M7.5 10.5L12 15l4.5-4.5"/><path d="M4 20h16"/>',
  refresh: '<path d="M20 7v5h-5"/><path d="M4 17v-5h5"/><path d="M6.1 8.2A7 7 0 0118.8 10M17.9 15.8A7 7 0 015.2 14"/>',
  check: '<path d="M4.5 12.5l5 5 10-11"/>',
  warning: '<path d="M12 3.5L22 20H2L12 3.5z"/><path d="M12 9v5"/><circle cx="12" cy="17" r="0.8" fill="currentColor" stroke="none"/>',
  target: '<circle cx="12" cy="12" r="8.5"/><circle cx="12" cy="12" r="4"/><circle cx="12" cy="12" r="1" fill="currentColor" stroke="none"/>',
  compass: '<circle cx="12" cy="12" r="9"/><path d="M15.5 8.5l-2 5-5 2 2-5 5-2z"/>',
  activity: '<path d="M3 12h4l2.4-7 4.2 14 2.4-7h5"/>',
  'chevron-right': '<path d="M9 5l7 7-7 7"/>',
  'chevron-left': '<path d="M15 5l-7 7 7 7"/>',
  'chevron-down': '<path d="M5 9l7 7 7-7"/>',
  'arrow-right': '<path d="M4 12h15"/><path d="M13 6l6 6-6 6"/>',
  'arrow-up-right': '<path d="M7 17L17 7"/><path d="M9 7h8v8"/>',
  drop: '<path d="M12 3c3.5 4.2 6 7 6 10.2A6 6 0 016 13.2C6 10 8.5 7.2 12 3z"/>',
  thermometer:
    '<path d="M10 13.8V5a2 2 0 114 0v8.8a4 4 0 11-4 0z"/><path d="M12 9v7"/>',
  wind: '<path d="M3 8h10a2.5 2.5 0 10-2.5-2.5"/><path d="M3 12h15a2.5 2.5 0 112.5 2.5"/><path d="M3 16h7a2.5 2.5 0 11-2.5 2.5"/>',
  flask: '<path d="M9 3h6"/><path d="M10 3v6l-5.2 8.8A2 2 0 006.5 21h11a2 2 0 001.7-3.2L14 9V3"/><path d="M7.5 15h9"/>',
  zap: '<path d="M13 2L4.5 13.5H11L10 22l8.5-11.5H12L13 2z"/>',
  play: '<path d="M7 4.5l12 7.5-12 7.5V4.5z"/>',
  pause: '<path d="M8 5v14M16 5v14"/>',
  'map-pin': '<path d="M12 21s7-5.6 7-11.2A7 7 0 005 9.8C5 15.4 12 21 12 21z"/><circle cx="12" cy="9.8" r="2.5"/>',
  stack: '<path d="M4 7l8-4 8 4-8 4-8-4z"/><path d="M4 12l8 4 8-4"/><path d="M4 17l8 4 8-4"/>',
  scan: '<path d="M4 8V5a1 1 0 011-1h3M16 4h3a1 1 0 011 1v3M20 16v3a1 1 0 01-1 1h-3M8 20H5a1 1 0 01-1-1v-3"/><path d="M4 12h16"/>',
  shield: '<path d="M12 3l8 3v5.5c0 4.8-3.4 8.2-8 9.5-4.6-1.3-8-4.7-8-9.5V6l8-3z"/><path d="M8.5 12l2.4 2.4 4.6-4.8"/>',
  info: '<circle cx="12" cy="12" r="9"/><path d="M12 11v5"/><circle cx="12" cy="7.8" r="0.9" fill="currentColor" stroke="none"/>',
  'circle-check': '<circle cx="12" cy="12" r="9"/><path d="M8 12.3l2.6 2.6 5.4-5.6"/>',
  history: '<path d="M3.5 12a8.5 8.5 0 103-6.5L3.5 8"/><path d="M3.5 3.5V8H8"/><path d="M12 8v4.5l3 1.8"/>',
  eye: '<path d="M2.5 12S6 5.5 12 5.5 21.5 12 21.5 12 18 18.5 12 18.5 2.5 12 2.5 12z"/><circle cx="12" cy="12" r="3"/>',
  wifi: '<path d="M4 9a12 12 0 0116 0"/><path d="M7 12.5a7.5 7.5 0 0110 0"/><path d="M10 16a3 3 0 014 0"/><circle cx="12" cy="19" r="0.9" fill="currentColor" stroke="none"/>',
  cpu: '<rect x="6" y="6" width="12" height="12" rx="2"/><rect x="9.5" y="9.5" width="5" height="5" rx="1"/><path d="M9 2.5V6M15 2.5V6M9 18v3.5M15 18v3.5M2.5 9H6M2.5 15H6M18 9h3.5M18 15h3.5"/>',
  sliders: '<path d="M4 7h9M17 7h3M4 17h3M11 17h9"/><circle cx="15" cy="7" r="2"/><circle cx="9" cy="17" r="2"/>',
  gauge: '<path d="M4 17a8.5 8.5 0 1116 0"/><path d="M12 13l4-4"/><circle cx="12" cy="13" r="1.3" fill="currentColor" stroke="none"/>',
  cloud: '<path d="M7 18a4 4 0 01-.6-8A5.5 5.5 0 0117 9.6 4.2 4.2 0 0117 18H7z"/>',
  'cloud-rain':
    '<path d="M7 15a4 4 0 01-.6-7.9A5.5 5.5 0 0117 6.6 4.2 4.2 0 0117 15H7z"/><path d="M8.6 18.2l-1 2.6M12.4 18.2l-1 2.6M16.2 18.2l-1 2.6"/>',
  'sun-uv': '<circle cx="12" cy="12" r="4"/><path d="M12 2.4v2M12 19.6v2M4.6 4.6l1.4 1.4M18 18l1.4 1.4M2.4 12h2M19.6 12h2M4.6 19.4L6 18M18 6l1.4-1.4"/><circle cx="12" cy="12" r="0.9" fill="currentColor" stroke="none"/>',
  compass2: '<circle cx="12" cy="12" r="9"/><path d="M15.2 8.8l-1.8 4.6-4.6 1.8 1.8-4.6 4.6-1.8z"/><path d="M12 3v2M12 19v2"/>',
  at: '<circle cx="12" cy="12" r="3.6"/><path d="M15.6 8.4v5.2a2.4 2.4 0 004.8 0V12a8.4 8.4 0 10-3.3 6.7"/>',
  message: '<path d="M4 5.5h16v11H9l-5 4v-15z"/><path d="M8 9.5h8M8 12.5h5"/>',
  key: '<circle cx="8" cy="14" r="4"/><path d="M11 11l8-8M16 4l3 3M13.5 6.5l2.5 2.5"/>',
  qr: '<rect x="4" y="4" width="6" height="6" rx="1"/><rect x="14" y="4" width="6" height="6" rx="1"/><rect x="4" y="14" width="6" height="6" rx="1"/><path d="M14 14h3v3h-3zM18 18h2v2h-2zM14 20h2M20 14v2"/>'
};

const current = computed(() => paths[props.name] || paths.leaf);
const previous = ref('');
const swapping = ref(false);
const playing = ref(false);
const triggerCount = ref(0);

let swapTimer = 0;
let playTimer = 0;

function play() {
  if (!props.anim || props.anim === 'replace') return;
  clearTimeout(playTimer);
  playing.value = false;
  triggerCount.value++;
  requestAnimationFrame(() => {
    playing.value = true;
    playTimer = setTimeout(() => {
      playing.value = false;
    }, 1050);
  });
}

function swapTo(prevPath) {
  previous.value = prevPath || '';
  swapping.value = true;
  clearTimeout(swapTimer);
  swapTimer = setTimeout(() => {
    swapping.value = false;
    previous.value = '';
  }, 360);
}

onMounted(() => {
  if (props.active) play();
});

watch(
  () => props.name,
  (n, o) => {
    if (o && n !== o) {
      swapTo(paths[o] || '');
      if (props.anim === 'replace') {
        // 替换动画由 swapping 样式完成
      } else if (props.anim) {
        play();
      }
    }
  }
);

watch(
  () => props.active,
  (v, old) => {
    if (v && !old) play();
  }
);

watch(
  () => props.trigger,
  () => play()
);

onBeforeUnmount(() => {
  clearTimeout(swapTimer);
  clearTimeout(playTimer);
});
</script>

<template>
  <span
    class="app-icon"
    :class="[`i-${name}`, anim ? `anim-${anim}` : '', { 'is-playing': playing, 'is-swapping': swapping, 'has-hover': hover }]"
    :data-anim="anim || 'none'"
    :style="{ width: `${size}px`, height: `${size}px`, '--icon-key': triggerCount }"
    aria-hidden="true"
  >
    <svg
      v-if="swapping && previous"
      class="icon-layer icon-old"
      :width="size"
      :height="size"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      :stroke-width="strokeWidth"
      stroke-linecap="round"
      stroke-linejoin="round"
      v-html="previous"
    />
    <svg
      :key="name"
      class="icon-layer icon-new"
      :width="size"
      :height="size"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      :stroke-width="strokeWidth"
      stroke-linecap="round"
      stroke-linejoin="round"
      v-html="current"
    />
  </span>
</template>
