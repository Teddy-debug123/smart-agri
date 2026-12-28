<script setup>
/** 统一页面头部：微服务标识 + 标题 + 说明 + 操作区 */
import Icon from './Icon.vue';

defineProps({
  eyebrow: { type: String, default: '' },
  title: { type: String, required: true },
  desc: { type: String, default: '' },
  service: { type: String, default: '' },
  icon: { type: String, default: 'leaf' }
});
</script>

<template>
  <header class="page-head" v-spring-reveal="{ y: 10, scale: 1 }">
    <div class="ph-main">
      <div class="ph-eyebrow">
        <span class="ph-mark"><Icon :name="icon" :size="15" /></span>
        <span class="ph-kicker">{{ eyebrow }}</span>
        <span v-if="service" class="svc-badge"><i></i>{{ service }}</span>
      </div>
      <h1>{{ title }}</h1>
      <p v-if="desc" class="ph-desc">{{ desc }}</p>
      <div v-if="$slots.meta" class="ph-meta"><slot name="meta" /></div>
    </div>
    <div v-if="$slots.actions" class="ph-actions"><slot name="actions" /></div>
  </header>
</template>
