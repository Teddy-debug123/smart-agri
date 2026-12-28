<script setup>
import Icon from './Icon.vue';
import { navItems } from '../router';

// 分组顺序参考大疆智农平台的左侧导航：总览 / 地图与监控 / 分析与监管 / 经营
const groups = [
  ['/overview'],
  ['/farm', '/device'],
  ['/data', '/alert'],
  ['/market', '/cart', '/orders']
];

const icons = {
  '/overview': 'overview',
  '/farm': 'farm',
  '/device': 'device',
  '/data': 'data',
  '/alert': 'alert',
  '/market': 'market',
  '/cart': 'box',
  '/orders': 'market'
};

const items = new Map(navItems.map((n) => [n.path, n]));
</script>

<template>
  <aside class="side">
    <div class="brand">
      <span class="mark"><Icon name="leaf" :size="18" /></span>
      <div class="txt">
        <strong>智慧农业</strong>
        <em>Smart Agri</em>
      </div>
    </div>

    <nav class="side-nav">
      <div v-for="(group, gi) in groups" :key="gi" class="nav-group">
        <router-link v-for="path in group" :key="path" :to="path">
          <Icon :name="icons[path] || 'overview'" :size="17" />
          <span>{{ items.get(path)?.title || path }}</span>
        </router-link>
      </div>
    </nav>
  </aside>
</template>
