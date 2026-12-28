<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue';
import Icon from './Icon.vue';
import VariableProgress from './VariableProgress.vue';
import { createManagedSpring } from '../motion/manager';

const props = defineProps({
  label: { type: String, required: true },
  value: { type: [String, Number], default: '-' },
  unit: { type: String, default: '' },
  icon: { type: String, default: 'overview' },
  tone: { type: String, default: 'green' }, // green | blue | amber | rose | ink
  progress: { type: Number, default: null },
  stage: { type: String, default: 'complete' },
  sub: { type: String, default: '' },
  delta: { type: String, default: '' },
  deltaDir: { type: String, default: 'up' }, // up | down | flat
  delay: { type: Number, default: 0 },
  clickable: { type: Boolean, default: false }
});

const display = ref(props.value);
let spring = null;

const isNumeric = (v) => typeof v === 'number' || (typeof v === 'string' && /^-?\d+(\.\d+)?$/.test(v));
const decimals = computed(() => (isNumeric(props.value) ? String(props.value).split('.')[1]?.length || 0 : 0));

function roll() {
  if (spring) spring.destroy();
  if (!isNumeric(props.value)) {
    display.value = props.value;
    return;
  }
  const target = Number(props.value);
  spring = createManagedSpring({
    from: 0,
    to: target,
    preset: 'snappy',
    onUpdate: (v) => {
      display.value = v.toFixed(decimals.value);
    }
  });
}

watch(
  () => props.value,
  () => roll(),
  { immediate: true }
);
onBeforeUnmount(() => spring && spring.destroy());
</script>

<template>
  <div
    class="card stat-card"
    :class="[`tone-${tone}`, { 'is-clickable': clickable }]"
    v-spring-reveal="{ delay, y: 18, scale: 0.985 }"
    v-spring-hover="{ y: -4, scale: 1.012 }"
  >
    <div class="stat-top">
      <span class="ico"><Icon :name="icon" :size="18" anim="pulse" :active="true" /></span>
      <span v-if="delta" class="stat-delta" :class="`is-${deltaDir}`">
        <Icon :name="deltaDir === 'down' ? 'chevron-down' : deltaDir === 'flat' ? 'minus' : 'arrow-up-right'" :size="11" />
        {{ delta }}
      </span>
    </div>
    <div class="k">{{ label }}</div>
    <div class="v">{{ display }}<small v-if="unit">{{ unit }}</small></div>
    <VariableProgress v-if="progress !== null" :value="progress" :stage="stage" :segments="14" :height="5" class="stat-progress" />
    <div v-if="sub" class="stat-sub">{{ sub }}</div>
    <slot />
  </div>
</template>
