<script setup>
import { computed } from 'vue';
import { useRoute } from 'vue-router';
import Icon from './Icon.vue';

defineProps({
  user: { type: Object, default: null }
});
const emit = defineEmits(['logout']);

const route = useRoute();
const title = computed(() => route.meta?.title || '概览');

const today = new Date();
const dateText = `${today.getMonth() + 1} 月 ${today.getDate()} 日 · ${
  ['周日', '周一', '周二', '周三', '周四', '周五', '周六'][today.getDay()]
}`;
</script>

<template>
  <header class="topbar">
    <div class="title">
      <h2>{{ title }}</h2>
      <span class="crumb">智慧农业 / {{ title }}</span>
    </div>

    <div class="right">
      <span class="date">{{ dateText }}</span>
      <span class="who" v-if="user">
        <span class="avatar">{{ (user.realName || '?').slice(0, 1) }}</span>
        <span class="meta">
          <b>{{ user.realName }}</b>
          <em>{{ user.farmName || '-' }}</em>
        </span>
      </span>
      <button class="icon-btn" v-if="user" title="退出登录" @click="emit('logout')">
        <Icon name="logout" :size="17" />
      </button>
    </div>
  </header>
</template>
