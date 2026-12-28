<script setup>
/**
 * 分段变量色彩进度条
 * 进度分段渲染，填充颜色随「阶段 + 当前进度」动态插值：
 * 空闲（灰绿）→ 运行（松绿）→ 预警（赭橙）→ 完成（深绿） / 错误（陶红）
 */
import { computed, onBeforeUnmount, ref, watch } from 'vue';
import { createManagedSpring } from '../motion/manager';
import { clamp, lerpColor } from '../motion/spring';

const props = defineProps({
  value: { type: Number, default: 0 },
  stage: { type: String, default: 'running' }, // idle | running | warn | complete | error
  segments: { type: Number, default: 16 },
  height: { type: Number, default: 8 },
  showValue: { type: Boolean, default: false },
  label: { type: String, default: '' }
});

const STAGE_COLORS = {
  idle: ['#93a198', '#b5c0b9'],
  running: ['#84ad96', '#2d8362'],
  warn: ['#d6a15f', '#c8654d'],
  complete: ['#62ad8b', '#246f54'],
  error: ['#d99261', '#c25245']
};

const displayed = ref(clamp(Number(props.value) || 0, 0, 100));
let spring = null;

function animateTo(target) {
  const next = clamp(Number(target) || 0, 0, 100);
  if (spring) spring.destroy();
  spring = createManagedSpring({
    from: displayed.value,
    to: next,
    preset: 'snappy',
    onUpdate: (v) => {
      displayed.value = v;
    }
  });
}

watch(
  () => props.value,
  (v) => animateTo(v)
);
onBeforeUnmount(() => spring && spring.destroy());

const colors = computed(() => {
  const palette = STAGE_COLORS[props.stage] || STAGE_COLORS.running;
  const t = clamp(displayed.value / 100, 0, 1);
  // 随着进度推进，起点与终点色都向高阶色偏移，形成连续变量色
  return {
    start: lerpColor(palette[0], palette[1], t * 0.45),
    end: lerpColor(palette[0], palette[1], 0.35 + t * 0.65)
  };
});

const segs = computed(() => {
  const n = Math.max(4, Math.floor(props.segments));
  const ratio = clamp(displayed.value / 100, 0, 1) * n;
  return Array.from({ length: n }, (_, i) => {
    const fill = clamp(ratio - i, 0, 1);
    // 每个分段的颜色沿整条进度做插值
    const t = (i + fill * 0.5) / n;
    return {
      fill,
      color: lerpColorHex(colors.value.start, colors.value.end, t),
      head: fill > 0 && fill < 1
    };
  });
});

function lerpColorHex(a, b, t) {
  // a / b 为 rgb() 字符串，直接线性插值
  const pa = a.match(/\d+/g).map(Number);
  const pb = b.match(/\d+/g).map(Number);
  const k = clamp(t, 0, 1);
  return `rgb(${Math.round(pa[0] + (pb[0] - pa[0]) * k)}, ${Math.round(pa[1] + (pb[1] - pa[1]) * k)}, ${Math.round(pa[2] + (pb[2] - pa[2]) * k)})`;
}

const pctText = computed(() => `${Math.round(clamp(displayed.value, 0, 100))}%`);
</script>

<template>
  <div class="vp" :class="`vp--${stage}`">
    <div v-if="label || showValue" class="vp-head">
      <span class="vp-label">{{ label }}</span>
      <span v-if="showValue" class="vp-value">{{ pctText }}</span>
    </div>
    <div
      class="vp-track"
      :style="{ height: `${height}px`, '--vp-gap': height >= 10 ? '3px' : '2px' }"
      role="progressbar"
      :aria-valuenow="Math.round(displayed)"
      aria-valuemin="0"
      aria-valuemax="100"
      :aria-label="label || '进度'"
    >
      <span v-for="(s, i) in segs" :key="i" class="vp-seg">
        <i
          class="vp-seg-fill"
          :class="{ 'is-head': s.head, 'is-full': s.fill >= 1 }"
          :style="{ transform: `scaleX(${s.fill.toFixed(4)})`, background: s.color }"
        />
      </span>
    </div>
  </div>
</template>
