<script setup>
/**
 * Interactive Dismiss 可手势退场面板（右侧抽屉 / 居中弹窗 / 底部浮层）
 * - 鼠标拖拽与触屏手势双适配（Pointer Events + pointer capture）
 * - 拖拽进度实时驱动位移、透明度、缩放、模糊与遮罩
 * - 中途反向 / 松手未达阈值时由弹簧平滑退回；达到距离或速度阈值则关闭
 * - 内部使用 Liquid Glass 磨砂基底
 */
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue';
import LiquidGlass from './LiquidGlass.vue';
import Icon from './Icon.vue';
import { createManagedSpring } from '../motion/manager';
import { clamp, lerp } from '../motion/spring';

const props = defineProps({
  open: { type: Boolean, default: false },
  side: { type: String, default: 'right' }, // right | center | bottom
  title: { type: String, default: '' },
  eyebrow: { type: String, default: '' },
  subtitle: { type: String, default: '' },
  width: { type: String, default: '460px' },
  dismissible: { type: Boolean, default: true }
});
const emit = defineEmits(['update:open', 'closed']);

const shown = ref(false);
const reveal = ref(0);
const dragOffset = ref(0);
const dragging = ref(false);
const panelRef = ref(null);
const size = ref({ w: 460, h: 620 });

let openSpring = null;
let dragSpring = null;
let drag = null;
let prevOverflow = '';

const total = computed(() => {
  if (props.side === 'right') return Math.max(280, size.value.w);
  if (props.side === 'bottom') return Math.max(220, size.value.h);
  return Math.max(300, size.value.h * 0.72);
});

const dragProgress = computed(() => clamp(Math.max(0, dragOffset.value) / total.value, 0, 1));

function measure() {
  const el = panelRef.value?.$el;
  if (el) {
    const r = el.getBoundingClientRect();
    if (r.width && r.height) size.value = { w: r.width, h: r.height };
  }
}

function lockScroll(lock) {
  if (typeof document === 'undefined') return;
  if (lock) {
    prevOverflow = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
  } else if (document.body.style.overflow === 'hidden') {
    document.body.style.overflow = prevOverflow || '';
  }
}

function animateReveal(to, preset) {
  if (openSpring) openSpring.destroy();
  openSpring = createManagedSpring({
    from: reveal.value,
    to,
    preset: preset || (to ? 'smooth' : 'snappy'),
    onUpdate: (v) => {
      reveal.value = v;
    },
    onComplete: () => {
      if (to === 0) {
        shown.value = false;
        dragOffset.value = 0;
        lockScroll(false);
        emit('closed');
      }
    }
  });
}

watch(
  () => props.open,
  (v) => {
    if (v) {
      lockScroll(true);
      dragOffset.value = 0;
      reveal.value = 0;
      shown.value = true;
      nextTick(() => {
        measure();
        animateReveal(1, 'smooth');
      });
    } else if (shown.value) {
      animateReveal(0, 'snappy');
    }
  },
  { immediate: true }
);

function requestClose() {
  if (!props.dismissible) return;
  emit('update:open', false);
}

/* ---------------- 拖拽手势 ---------------- */
function onDown(e) {
  if (!props.dismissible || !shown.value) return;
  if (e.pointerType === 'mouse' && e.button !== 0) return;
  if (e.target.closest('button, input, textarea, select, a, [data-no-dismiss]')) return;
  drag = {
    id: e.pointerId,
    startX: e.clientX,
    startY: e.clientY,
    lastOffset: 0,
    lastT: performance.now(),
    velocity: 0,
    started: false,
    pointerType: e.pointerType
  };
}

function onMove(e) {
  if (!drag || e.pointerId !== drag.id) return;
  const dx = e.clientX - drag.startX;
  const dy = e.clientY - drag.startY;
  const horizontal = props.side === 'right';
  const primary = horizontal ? dx : dy;
  const secondary = horizontal ? dy : dx;

  if (!drag.started) {
    // 主方向手势不明确时先观察；纵向滚动优先于右侧抽屉横向关闭
    if (Math.abs(secondary) > 10 && Math.abs(secondary) > Math.abs(primary)) {
      drag = null;
      return;
    }
    if (Math.abs(primary) < 7) return;
    drag.started = true;
    dragging.value = true;
    if (dragSpring) {
      dragSpring.destroy();
      dragSpring = null;
    }
    try {
      e.currentTarget.setPointerCapture(e.pointerId);
    } catch (err) {
      /* ignore */
    }
  }
  e.preventDefault();
  // 反向拖动给轻微阻尼，提示“可取消”，松手弹簧回位
  const offset = primary < 0 ? Math.max(-22, primary * 0.16) : Math.min(total.value * 1.08, primary);
  const now = performance.now();
  const dt = Math.max(8, now - drag.lastT);
  drag.velocity = (offset - drag.lastOffset) / dt;
  drag.lastOffset = offset;
  drag.lastT = now;
  dragOffset.value = offset;
}

function onUp(e) {
  if (!drag || (e && e.pointerId !== drag.id)) return;
  const info = drag;
  drag = null;
  if (!info.started) return;
  dragging.value = false;
  const progress = clamp(Math.max(0, dragOffset.value) / total.value, 0, 1);
  const shouldDismiss = progress > 0.28 || info.velocity > 0.55;
  if (shouldDismiss) {
    // 保持当前拖拽偏移，由关闭弹簧接管，避免跳变
    emit('update:open', false);
    if (!props.open) {
      // 防御：父级未同步 v-model 时，直接内部关
      animateReveal(0, 'snappy');
    }
  } else {
    if (dragSpring) dragSpring.destroy();
    dragSpring = createManagedSpring({
      from: dragOffset.value,
      to: 0,
      preset: 'bouncy',
      onUpdate: (v) => {
        dragOffset.value = v;
      },
      onComplete: () => {
        dragOffset.value = 0;
      }
    });
  }
}

function onKey(e) {
  if (e.key === 'Escape' && props.open && props.dismissible) requestClose();
}

watch(
  () => props.open,
  (v) => {
    if (typeof window === 'undefined') return;
    if (v) window.addEventListener('keydown', onKey);
    else window.removeEventListener('keydown', onKey);
  },
  { immediate: true }
);

onBeforeUnmount(() => {
  if (typeof window !== 'undefined') window.removeEventListener('keydown', onKey);
  if (openSpring) openSpring.destroy();
  if (dragSpring) dragSpring.destroy();
  lockScroll(false);
});

const panelStyle = computed(() => {
  const r = reveal.value;
  const p = dragProgress.value;
  if (props.side === 'right') {
    const tx = (1 - r) * (total.value + 36) + dragOffset.value;
    return {
      width: props.width,
      transform: `translate3d(${tx.toFixed(2)}px, 0, 0) scale(${(1 - p * 0.035).toFixed(4)})`,
      opacity: clamp(1 - p * 0.45, 0, 1) * clamp(r * 1.2, 0, 1),
      filter: p > 0.004 ? `blur(${(p * 5).toFixed(2)}px)` : 'none'
    };
  }
  if (props.side === 'bottom') {
    const ty = (1 - r) * (total.value + 28) + dragOffset.value;
    return {
      width: props.width,
      transform: `translate3d(0, ${ty.toFixed(2)}px, 0) scale(${(1 - p * 0.03).toFixed(4)})`,
      opacity: clamp(1 - p * 0.4, 0, 1) * clamp(r * 1.2, 0, 1),
      filter: p > 0.004 ? `blur(${(p * 4.5).toFixed(2)}px)` : 'none'
    };
  }
  const ty = (1 - r) * 42 + dragOffset.value;
  const scale = lerp(0.93, 1, clamp(r, 0, 1)) * (1 - p * 0.045);
  return {
    width: props.width,
    transform: `translate3d(0, ${ty.toFixed(2)}px, 0) scale(${scale.toFixed(4)})`,
    opacity: clamp(r, 0, 1) * clamp(1 - p * 0.45, 0, 1),
    filter: p > 0.004 ? `blur(${(p * 5).toFixed(2)}px)` : 'none'
  };
});

const scrimStyle = computed(() => ({
  opacity: clamp(reveal.value * 0.52 * (1 - dragProgress.value * 0.78), 0, 1)
}));
</script>

<template>
  <Teleport to="body">
    <div v-if="shown" class="sheet-root" :class="[`sheet-root--${side}`, { 'is-dragging': dragging }]">
      <div class="sheet-scrim" :style="scrimStyle" @click="requestClose"></div>
      <LiquidGlass
        ref="panelRef"
        class="sheet-panel"
        :class="[`sheet-panel--${side}`, { 'is-draggable': dismissible }]"
        :variant="side === 'center' ? 'modal' : 'popover'"
        :radius="side === 'center' ? 24 : 24"
        :elevation="2"
        role="dialog"
        aria-modal="true"
        :style="panelStyle"
        @pointerdown="onDown"
        @pointermove="onMove"
        @pointerup="onUp"
        @pointercancel="onUp"
      >
        <div class="sheet-grab" aria-hidden="true"><i></i></div>
        <header class="sheet-head">
          <div class="sheet-title">
            <span v-if="eyebrow" class="sheet-eyebrow">{{ eyebrow }}</span>
            <h3>{{ title }}</h3>
            <p v-if="subtitle">{{ subtitle }}</p>
          </div>
          <div class="sheet-actions">
            <slot name="actions" />
            <button v-if="dismissible" type="button" class="icon-btn soft" aria-label="关闭面板" @click="requestClose">
              <Icon name="close" :size="16" anim="wobble" hover :active="open" />
            </button>
          </div>
        </header>
        <div class="sheet-body" data-sheet-scroll>
          <slot />
        </div>
      </LiquidGlass>
    </div>
  </Teleport>
</template>
