<script setup>
/** 全局粒子弥散反馈层：瞬时、轻量、不拦截交互 */
import { particles } from '../motion/particles';
</script>

<template>
  <Teleport to="body">
    <div class="particle-layer" aria-hidden="true">
      <span
        v-for="p in particles.list"
        :key="p.id"
        class="particle"
        :class="`particle--${p.kind}`"
        :style="{
          left: `${p.x}px`,
          top: `${p.y}px`,
          width: `${p.size}px`,
          height: `${p.size}px`,
          background: p.color,
          '--pdx': `${p.dx.toFixed(1)}px`,
          '--pdy': `${p.dy.toFixed(1)}px`,
          '--pdur': `${p.duration}ms`,
          '--pdelay': `${p.delay}ms`
        }"
      />
    </div>
  </Teleport>
</template>
