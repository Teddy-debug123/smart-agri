<script setup>
/**
 * 橡皮筋边界回弹滚动容器
 * - 横向：支持滚轮、鼠标拖拽与触屏拖拽，越界按 sqrt 阻力拉伸，松手弹簧归位
 * - 纵向：原生滚动 + 滚轮越界拉伸回弹
 */
import { onBeforeUnmount, onMounted, ref } from 'vue';
import { createManagedSpring } from '../motion/manager';

const props = defineProps({
  axis: { type: String, default: 'x' }, // x | y
  maxStretch: { type: Number, default: 46 },
  drag: { type: Boolean, default: true }
});

const viewport = ref(null);
const inner = ref(null);
let offsetSpring = null;
let settleTimer = 0;
let over = 0;
let dead = false;

/* ---------- 越界阻力：开方衰减，永远不溢出差值上限 ---------- */
function rubber(distance) {
  const d = Math.abs(distance);
  const pulled = Math.min(props.maxStretch, Math.sqrt(d) * 4.4);
  return Math.sign(distance) * pulled;
}

function ensureSpring() {
  if (!offsetSpring) {
    offsetSpring = createManagedSpring({
      from: 0,
      to: 0,
      preset: 'snappy',
      onUpdate: (v) => applyOffset(v)
    });
  }
  return offsetSpring;
}

function applyOffset(v) {
  if (!inner.value) return;
  const x = props.axis === 'x' ? v : 0;
  const y = props.axis === 'y' ? v : 0;
  inner.value.style.transform = Math.abs(v) < 0.05 ? '' : `translate3d(${x.toFixed(2)}px, ${y.toFixed(2)}px, 0)`;
  if (viewport.value) viewport.value.style.setProperty('--rubber', v.toFixed(2));
}

function setStretch(v) {
  ensureSpring().setTarget(v);
}

function bounds() {
  const el = viewport.value;
  if (!el) return { max: 0, pos: 0 };
  if (props.axis === 'x') {
    return { max: Math.max(0, el.scrollWidth - el.clientWidth), pos: el.scrollLeft };
  }
  return { max: Math.max(0, el.scrollHeight - el.clientHeight), pos: el.scrollTop };
}

function onWheel(e) {
  if (!viewport.value) return;
  if (e.ctrlKey) return;
  const b = bounds();
  if (b.max <= 1) return;
  const delta = props.axis === 'x' ? (Math.abs(e.deltaX) > Math.abs(e.deltaY) ? e.deltaX : e.deltaY) : e.deltaY;
  if (!delta) return;
  const atStart = b.pos <= 0.5;
  const atEnd = b.pos >= b.max - 0.5;
  const pullingStart = atStart && delta < 0;
  const pullingEnd = atEnd && delta > 0;
  if (pullingStart || pullingEnd) {
    e.preventDefault();
    over += Math.abs(delta);
    setStretch(pullingStart ? rubber(over) : -rubber(over));
    clearTimeout(settleTimer);
    settleTimer = setTimeout(release, 110);
  } else if (over > 0) {
    over = 0;
    setStretch(0);
  }
}

function release() {
  over = 0;
  if (offsetSpring) offsetSpring.setTarget(0);
}

/* ---------- 指针拖拽（鼠标 + 触屏统一用 Pointer Events） ---------- */
let dragState = null;
let suppressClick = false;

function onPointerDown(e) {
  if (!props.drag || props.axis !== 'x' || !props.drag) return;
  if (e.pointerType === 'mouse' && e.button !== 0) return;
  if (e.target.closest('input, select, textarea')) return;
  dragState = {
    id: e.pointerId,
    x: e.clientX,
    y: e.clientY,
    startScroll: viewport.value?.scrollLeft || 0,
    moved: false,
    captured: false,
    pointerType: e.pointerType
  };
}

function onPointerMove(e) {
  if (!dragState || e.pointerId !== dragState.id || !viewport.value) return;
  const dx = e.clientX - dragState.x;
  const dy = e.clientY - dragState.y;
  if (!dragState.moved && Math.hypot(dx, dy) < 6) return;
  if (!dragState.moved) {
    dragState.moved = true;
    skipClickOnce.value = true;
    try {
      viewport.value.setPointerCapture(e.pointerId);
      dragState.captured = true;
    } catch (err) {
      /* ignore */
    }
  }
  if (Math.abs(dy) > Math.abs(dx) * 1.4 && props.axis === 'x') {
    // 明显纵向手势：不拦截，交给页面滚动
    return;
  }
  if (dragState.moved) e.preventDefault();
  const b = bounds();
  if (b.max <= 1) return;
  const target = dragState.startScroll - dx;
  clearTimeout(settleTimer);
  if (target < 0) {
    viewport.value.scrollLeft = 0;
    over = -target;
    setStretch(rubber(over));
  } else if (target > b.max) {
    viewport.value.scrollLeft = b.max;
    over = target - b.max;
    setStretch(-rubber(over));
  } else {
    over = 0;
    setStretch(0);
    viewport.value.scrollLeft = target;
  }
}

function endDrag(e) {
  if (!dragState || (e && e.pointerId !== dragState.id)) return;
  if (dragState.captured) {
    try {
      viewport.value?.releasePointerCapture(dragState.id);
    } catch (err) {
      /* ignore */
    }
  }
  const moved = dragState.moved;
  dragState = null;
  if (moved) {
    over = 0;
    if (offsetSpring) offsetSpring.setTarget(0);
    setTimeout(() => {
      skipClickOnce.value = false;
    }, 30);
  }
}

const skipClickOnce = ref(false);
function onClickCapture(e) {
  if (skipClickOnce.value) {
    e.stopPropagation();
    e.preventDefault();
  }
}

let wheelEl = null;
onMounted(() => {
  wheelEl = viewport.value;
  if (wheelEl) {
    wheelEl.addEventListener('wheel', onWheel, { passive: false });
    wheelEl.addEventListener('pointerdown', onPointerDown);
    wheelEl.addEventListener('pointermove', onPointerMove);
    wheelEl.addEventListener('pointerup', endDrag);
    wheelEl.addEventListener('pointercancel', endDrag);
    wheelEl.addEventListener('click', onClickCapture, true);
  }
});

onBeforeUnmount(() => {
  dead = true;
  clearTimeout(settleTimer);
  if (offsetSpring) offsetSpring.destroy();
  if (wheelEl) {
    wheelEl.removeEventListener('wheel', onWheel);
    wheelEl.removeEventListener('pointerdown', onPointerDown);
    wheelEl.removeEventListener('pointermove', onPointerMove);
    wheelEl.removeEventListener('pointerup', endDrag);
    wheelEl.removeEventListener('pointercancel', endDrag);
    wheelEl.removeEventListener('click', onClickCapture, true);
  }
});
</script>

<template>
  <div ref="viewport" class="rubber-scroll" :class="`rubber--${axis}`">
    <div ref="inner" class="rubber-inner">
      <slot />
    </div>
  </div>
</template>
