<script setup>
/**
 * 适宜性得分进度环
 * 进度弧绑定渐变变量色：空闲 → 运行 → 预警 → 完成，颜色随得分插值动态变化。
 */
import { computed, onBeforeUnmount, ref, useId, watch } from 'vue';
import { createManagedSpring } from '../motion/manager';
import { clamp, lerpColor } from '../motion/spring';

const props = defineProps({
  score: { type: Number, default: 0 },
  size: { type: Number, default: 168 },
  stroke: { type: Number, default: 12 },
  stage: { type: String, default: '' }, // idle | running | warn | complete | error
  label: { type: String, default: '综合得分' },
  unit: { type: String, default: '分' },
  decimals: { type: Number, default: 1 }
});

const uid = `ring-${useId().replace(/[^a-zA-Z0-9]/g, '')}`;
const displayed = ref(0);
let spring = null;

function start(target) {
  const to = clamp(Number(target) || 0, 0, 100);
  if (spring) spring.destroy();
  spring = createManagedSpring({
    from: displayed.value,
    to,
    preset: 'smooth',
    onUpdate: (v) => {
      displayed.value = v;
    }
  });
}

watch(
  () => props.score,
  (v) => start(v),
  { immediate: true }
);
onBeforeUnmount(() => spring && spring.destroy());

const resolvedStage = computed(() => {
  if (props.stage) return props.stage;
  if (!props.score) return 'idle';
  if (props.score >= 85) return 'complete';
  if (props.score >= 70) return 'warn';
  return 'error';
});

const PALETTE = {
  idle: ['#aab8b0', '#7f9187'],
  running: ['#a2c1af', '#3e8a6b'],
  warn: ['#e0b070', '#c67a46'],
  error: ['#e08f79', '#bb4f44'],
  complete: ['#8bc7a9', '#2f8362']
};

const stops = computed(() => {
  const p = PALETTE[resolvedStage.value] || PALETTE.running;
  const t = clamp(displayed.value / 100, 0, 1);
  return {
    start: lerpColor(p[0], p[1], t * 0.5),
    end: lerpColor(p[0], p[1], 0.35 + t * 0.65),
    soft: lerpColor(p[0], p[1], 0.25)
  };
});

const radius = computed(() => (props.size - props.stroke) / 2);
const center = computed(() => props.size / 2);
const dash = computed(() => `${clamp(displayed.value, 0, 100).toFixed(2)} ${(100 - clamp(displayed.value, 0, 100)).toFixed(2)}`);
const scoreText = computed(() => Number(displayed.value).toFixed(props.decimals));
</script>

<template>
  <div
    class="score-ring"
    :class="`ring--${resolvedStage}`"
    :style="{ width: `${size}px`, height: `${size}px` }"
    role="img"
    :aria-label="`${label} ${scoreText} ${unit}`"
  >
    <svg :width="size" :height="size" :viewBox="`0 0 ${size} ${size}`">
      <defs>
        <linearGradient :id="uid" x1="0%" y1="0%" x2="100%" y2="100%">
          <stop offset="0%" :stop-color="stops.start" />
          <stop offset="100%" :stop-color="stops.end" />
        </linearGradient>
      </defs>
      <g :transform="`rotate(-90 ${center} ${center})`">
        <circle
          class="ring-track"
          :cx="center"
          :cy="center"
          :r="radius"
          fill="none"
          pathLength="100"
          :stroke-width="stroke"
          stroke-dasharray="2.4 1.3"
          stroke-linecap="round"
        />
        <circle
          class="ring-glow"
          :cx="center"
          :cy="center"
          :r="radius"
          fill="none"
          pathLength="100"
          :stroke="stops.end"
          :stroke-width="stroke + 7"
          :stroke-dasharray="dash"
          stroke-linecap="round"
          opacity="0.12"
        />
        <circle
          class="ring-arc"
          :cx="center"
          :cy="center"
          :r="radius"
          fill="none"
          pathLength="100"
          :stroke="`url(#${uid})`"
          :stroke-width="stroke"
          :stroke-dasharray="dash"
          stroke-linecap="round"
        />
      </g>
    </svg>
    <div class="ring-center">
      <slot>
        <div class="ring-score">
          <b>{{ scoreText }}</b>
          <small>{{ unit }}</small>
        </div>
        <span class="ring-label">{{ label }}</span>
      </slot>
    </div>
  </div>
</template>
