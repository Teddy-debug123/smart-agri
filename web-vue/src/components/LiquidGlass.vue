<script setup>
/**
 * Liquid Glass 液态玻璃容器
 * 用于悬浮面板、筛选浮层、详情弹窗、地块点击气泡、灵动岛面板。
 * - 指针悬停 / 移动 / 页面滚动时，边缘通过 SVG 位移场产生柔和的流体形变（不溢边）
 * - 毛玻璃的模糊强度与底色透明度随滚动距离、悬停和动效强度动态调整
 * - 深浅主题自适应；动效关闭或降低强度时形变自动收敛为静态磨砂玻璃
 */
import { computed, onBeforeUnmount, ref, useId, watch } from 'vue';
import { createManagedSpring, intensityScale, motion, pointer, scrollInfo } from '../motion/manager';
import { clamp } from '../motion/spring';

const props = defineProps({
  tag: { type: String, default: 'div' },
  variant: { type: String, default: 'panel' }, // panel | popover | modal | bubble | pill
  interactive: { type: Boolean, default: true },
  radius: { type: Number, default: 18 },
  deform: { type: Number, default: 1 },
  elevation: { type: Number, default: 1 } // 0 | 1 | 2
});

const uid = `lg-${useId().replace(/[^a-zA-Z0-9]/g, '')}`;
const hover = ref(0);
const liveDeform = ref(0);
const coords = ref({ x: 50, y: 30 });
let hoverSpring = null;
let deformSpring = null;
let loopRaf = 0;
let active = false;

function ensureHoverSpring() {
  if (!hoverSpring) {
    hoverSpring = createManagedSpring({
      from: 0,
      to: 0,
      preset: 'smooth',
      onUpdate: (v) => {
        hover.value = v;
        pump();
      }
    });
  }
  return hoverSpring;
}

function ensureDeformSpring() {
  if (!deformSpring) {
    deformSpring = createManagedSpring({
      from: 0,
      to: 0,
      preset: 'smooth',
      onUpdate: (v) => {
        liveDeform.value = v;
      }
    });
  }
  return deformSpring;
}

function deformTarget() {
  if (!motion.enabled) return 0;
  const k = intensityScale();
  const base = hover.value * 0.36;
  const activity = pointer.energy * 0.5 + scrollInfo.energy * 0.55;
  return clamp((base + activity * (0.35 + hover.value * 0.65)) * props.deform, 0, 1.6) * k;
}

function pump() {
  if (loopRaf) return;
  const tick = () => {
    loopRaf = 0;
    const target = deformTarget();
    ensureDeformSpring().setTarget(target);
    if (Math.abs(target - liveDeform.value) > 0.01 || active) {
      loopRaf = requestAnimationFrame(tick);
    }
  };
  loopRaf = requestAnimationFrame(tick);
}

function onEnter() {
  active = true;
  if (!motion.enabled) return;
  ensureHoverSpring().setTarget(1);
  pump();
}

function onLeave() {
  active = false;
  if (hoverSpring) hoverSpring.setTarget(0);
  if (deformSpring) deformSpring.setTarget(0);
}

function onMove(e) {
  const rect = e.currentTarget.getBoundingClientRect();
  if (!rect.width || !rect.height) return;
  coords.value = {
    x: clamp(((e.clientX - rect.left) / rect.width) * 100, 0, 100),
    y: clamp(((e.clientY - rect.top) / rect.height) * 100, 0, 100)
  };
  if (motion.enabled) pump();
}

watch(
  () => [scrollInfo.energy, pointer.energy, motion.enabled, motion.intensity],
  () => {
    if (motion.enabled) pump();
    else {
      liveDeform.value = 0;
      if (deformSpring) deformSpring.setTarget(0, { immediate: true });
    }
  }
);

onBeforeUnmount(() => {
  cancelAnimationFrame(loopRaf);
  if (hoverSpring) hoverSpring.destroy();
  if (deformSpring) deformSpring.destroy();
});

const BASE_ALPHA = { panel: 0.64, popover: 0.7, modal: 0.76, bubble: 0.62, pill: 0.58 };
const BASE_BLUR = { panel: 18, popover: 22, modal: 28, bubble: 16, pill: 14 };

const rootStyle = computed(() => {
  const dark = motion.theme === 'dark';
  const d = clamp(liveDeform.value, 0, 1.5);
  const baseA = BASE_ALPHA[props.variant] ?? 0.64;
  const baseB = BASE_BLUR[props.variant] ?? 18;
  const scrollShift = scrollInfo.progress * (dark ? 0.08 : 0.1);
  const alpha = clamp(baseA + scrollShift + hover.value * 0.04 - d * 0.09, 0.38, 0.9);
  const blur = baseB + Math.round(d * 8 + scrollInfo.progress * 5 + hover.value * 2);
  return {
    '--lg-radius': `${props.radius}px`,
    '--lg-alpha': alpha.toFixed(3),
    '--lg-blur': `${blur}px`,
    '--lg-deform': d.toFixed(3),
    '--lg-mx': `${coords.value.x}%`,
    '--lg-my': `${coords.value.y}%`,
    '--lg-hover': hover.value.toFixed(3),
    '--lg-glass-rgb': dark ? '17, 28, 22' : '255, 255, 255',
    '--lg-tint-rgb': dark ? '126, 186, 154' : '90, 134, 110',
    '--lg-filter': `url(#${uid})`,
    '--lg-elev': props.elevation
  };
});

const displacement = computed(() => (motion.enabled ? 1.8 + clamp(liveDeform.value, 0, 1.5) * 9 : 0));
const noiseFreq = computed(() => {
  const d = clamp(liveDeform.value, 0, 1.5);
  return `${(0.011 + d * 0.006).toFixed(4)} ${(0.016 + d * 0.009).toFixed(4)}`;
});
</script>

<template>
  <component
    :is="tag"
    class="lg"
    :class="[`lg--${variant}`, { 'lg--interactive': interactive, 'lg--dark': motion.theme === 'dark' }]"
    :style="rootStyle"
    @pointerenter="onEnter"
    @pointerleave="onLeave"
    @pointermove="onMove"
    @wheel.passive="pump"
  >
    <svg class="lg-defs" width="0" height="0" aria-hidden="true" focusable="false">
      <defs>
        <filter :id="uid" x="-20%" y="-20%" width="140%" height="140%" color-interpolation-filters="sRGB">
          <feTurbulence type="fractalNoise" :baseFrequency="noiseFreq" numOctaves="2" seed="11" result="noise" />
          <feDisplacementMap in="SourceGraphic" in2="noise" :scale="displacement" xChannelSelector="R" yChannelSelector="G" />
        </filter>
      </defs>
    </svg>

    <span class="lg-base" aria-hidden="true"></span>
    <span class="lg-edge" aria-hidden="true"></span>
    <span class="lg-rim" aria-hidden="true"></span>
    <span class="lg-specular" aria-hidden="true"></span>
    <div class="lg-content">
      <slot />
    </div>
  </component>
</template>
