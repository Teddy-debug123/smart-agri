<script setup>
/**
 * 分段控件：高亮滑块使用弹簧引擎在选项间做流体位移（锚点跟随）
 */
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue';
import { createManagedSpring } from '../motion/manager';
import Icon from './Icon.vue';

const props = defineProps({
  modelValue: { type: [String, Number], default: '' },
  options: { type: Array, default: () => [] }, // [{ value, label, icon?, hint? }] 或 string[]
  size: { type: String, default: 'md' }, // sm | md
  ariaLabel: { type: String, default: '分段选择' }
});
const emit = defineEmits(['update:modelValue', 'change']);

const normalized = computed(() =>
  props.options.map((o) => (typeof o === 'object' ? o : { value: o, label: String(o) }))
);

const wrap = ref(null);
const btns = ref([]);
const indicator = ref({ x: 0, w: 0, ready: false });
let xSpring = null;
let wSpring = null;

function stopSprings() {
  if (xSpring) xSpring.destroy();
  if (wSpring) wSpring.destroy();
  xSpring = null;
  wSpring = null;
}

function measure(instant = false) {
  if (!wrap.value) return;
  const idx = normalized.value.findIndex((o) => o.value === props.modelValue);
  const btn = btns.value[idx >= 0 ? idx : 0];
  if (!btn) return;
  const targetX = btn.offsetLeft;
  const targetW = btn.offsetWidth;
  if (instant || !indicator.value.ready) {
    stopSprings();
    indicator.value = { x: targetX, w: targetW, ready: true };
    return;
  }
  if (xSpring) xSpring.destroy();
  if (wSpring) wSpring.destroy();
  const fromX = indicator.value.x;
  const fromW = indicator.value.w;
  indicator.value = { ...indicator.value, x: targetX };
  xSpring = createManagedSpring({
    from: fromX,
    to: targetX,
    preset: 'snappy',
    onUpdate: (v) => {
      indicator.value = { ...indicator.value, x: v };
    }
  });
  const wCur = { v: fromW };
  wSpring = createManagedSpring({
    from: fromW,
    to: targetW,
    preset: 'snappy',
    onUpdate: (v) => {
      wCur.v = v;
      indicator.value = { ...indicator.value, w: v };
    }
  });
}

function select(opt) {
  if (opt.value === props.modelValue) return;
  emit('update:modelValue', opt.value);
  emit('change', opt.value);
}

watch(
  () => props.modelValue,
  () => nextTick(() => measure(false))
);
watch(
  () => props.options,
  () => nextTick(() => measure(false)),
  { deep: true }
);

let ro = null;
onMounted(() => {
  nextTick(() => measure(true));
  if (window.ResizeObserver && wrap.value) {
    ro = new ResizeObserver(() => measure(true));
    ro.observe(wrap.value);
  }
});
onBeforeUnmount(() => {
  stopSprings();
  if (ro) ro.disconnect();
});
</script>

<template>
  <div ref="wrap" class="seg" :class="`seg--${size}`" role="tablist" :aria-label="ariaLabel">
    <span
      v-show="indicator.ready"
      class="seg-indicator"
      :style="{ width: `${indicator.w}px`, transform: `translate3d(${indicator.x}px, 0, 0)` }"
      aria-hidden="true"
    />
    <button
      v-for="(opt, i) in normalized"
      :key="opt.value"
      :ref="(el) => (btns[i] = el)"
      type="button"
      class="seg-btn"
      :class="{ 'is-active': opt.value === modelValue }"
      role="tab"
      :aria-selected="opt.value === modelValue"
      @click="select(opt)"
    >
      <Icon v-if="opt.icon" :name="opt.icon" :size="size === 'sm' ? 14 : 15" :anim="opt.value === modelValue ? 'pulse' : ''" :active="opt.value === modelValue" />
      <span>{{ opt.label }}</span>
      <em v-if="opt.hint">{{ opt.hint }}</em>
    </button>
  </div>
</template>
