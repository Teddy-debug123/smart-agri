<script setup>
/**
 * 跨微服务数据下钻路径 / 变更溯源串联
 * 节点之间以流动光点串联，当前站点的脉冲动效表达数据流转位置。
 */
import Icon from './Icon.vue';

defineProps({
  steps: { type: Array, default: () => [] }, // [{ label, service, icon, status, hint }]
  compact: { type: Boolean, default: false }
});
const emit = defineEmits(['select']);
</script>

<template>
  <div class="trace-rail" :class="{ 'is-compact': compact }" role="list" aria-label="跨微服务追踪路径">
    <template v-for="(s, i) in steps" :key="i">
      <button
        type="button"
        class="trace-node"
        :class="[`is-${s.status || 'pending'}`, { 'is-clickable': s.to || s.clickable }]"
        role="listitem"
        :title="s.hint || s.label"
        @click="emit('select', s, i)"
      >
        <span class="trace-dot">
          <Icon :name="s.icon || 'activity'" :size="14" :anim="s.status === 'active' ? 'pulse' : ''" :active="s.status === 'active'" />
        </span>
        <span class="trace-text">
          <b>{{ s.label }}</b>
          <em v-if="s.service">{{ s.service }}</em>
        </span>
      </button>
      <span v-if="i < steps.length - 1" class="trace-link" :class="{ 'is-live': s.status === 'done' || s.status === 'active' }" aria-hidden="true">
        <i></i>
      </span>
    </template>
  </div>
</template>
