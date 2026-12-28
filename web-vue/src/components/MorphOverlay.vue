<script setup>
/**
 * 同源连续卡片缩放转场浮层
 * 从来源卡片矩形出发，由弹簧进度形变到目标容器矩形，完成后淡出并交还目标内容。
 */
import { computed, onBeforeUnmount, ref, watch } from 'vue';
import Icon from './Icon.vue';
import { morphState, finishMorph } from '../motion/morph';
import { createManagedSpring } from '../motion/manager';
import { clamp, lerp } from '../motion/spring';

const progress = ref(0);
let spring = null;
let timer = 0;

function stopAll() {
  if (spring) {
    spring.destroy();
    spring = null;
  }
  clearTimeout(timer);
}

function runMorph() {
  stopAll();
  progress.value = 0;
  spring = createManagedSpring({
    from: 0,
    to: 1,
    preset: 'smooth',
    onUpdate: (v) => {
      progress.value = v;
    },
    onComplete: () => {
      timer = setTimeout(() => finishMorph(), 90);
    }
  });
}

watch(
  () => morphState.phase,
  (phase) => {
    if (phase === 'morph') {
      runMorph();
    } else if (phase === 'fade') {
      stopAll();
      timer = setTimeout(() => finishMorph(), 260);
    }
  }
);

onBeforeUnmount(stopAll);

const ghostStyle = computed(() => {
  const from = morphState.from;
  if (!from) return {};
  const to = morphState.to || from;
  const p = clamp(progress.value, 0, 1);
  const x = lerp(from.x, to.x, p);
  const y = lerp(from.y, to.y, p);
  const w = lerp(from.w, to.w, p);
  const h = lerp(from.h, to.h, p);
  const r = lerp(Math.min(18, from.h / 2), Math.min(24, to.h / 2), p);
  return {
    left: `${x.toFixed(2)}px`,
    top: `${y.toFixed(2)}px`,
    width: `${w.toFixed(2)}px`,
    height: `${h.toFixed(2)}px`,
    borderRadius: `${r.toFixed(2)}px`,
    opacity: morphState.phase === 'fade' ? 0 : 1
  };
});

const contentCompact = computed(() => clamp(1 - progress.value * 3.2, 0, 1));
const contentFull = computed(() => clamp(progress.value * 2.4 - 0.55, 0, 1));
</script>

<template>
  <Teleport to="body">
    <div v-if="morphState.active && morphState.from" class="morph-layer" aria-hidden="true">
      <div class="morph-ghost" :class="[`tone-${morphState.tone}`, `phase-${morphState.phase}`]" :style="ghostStyle">
        <span class="morph-shine"></span>
        <div class="morph-compact" :style="{ opacity: contentCompact }">
          <span class="morph-ico"><Icon :name="morphState.icon" :size="16" /></span>
          <b>{{ morphState.title || '查看详情' }}</b>
        </div>
        <div class="morph-full" :style="{ opacity: contentFull }">
          <div class="morph-full-head">
            <span class="morph-ico lg"><Icon :name="morphState.icon" :size="22" /></span>
            <div>
              <span class="morph-eyebrow">SAME-SOURCE MORPH · 同源转场</span>
              <b>{{ morphState.title }}</b>
              <small v-if="morphState.meta">{{ morphState.meta }}</small>
            </div>
          </div>
          <div class="morph-skeleton">
            <i style="width: 42%"></i>
            <i style="width: 68%"></i>
            <i style="width: 54%"></i>
          </div>
        </div>
      </div>
    </div>
  </Teleport>
</template>
