<script setup>
/**
 * 第 6 帧 · 系统与入口
 * 夜晚温室整屏实拍，巨型字标 + 服务名走马灯 + 进入控制台，页脚收束整段叙事。
 */
const SERVICES = [
  'AGRI-GATEWAY',
  'AGRI-FARM',
  'AGRI-DEVICE',
  'AGRI-DATA',
  'AGRI-STRESS',
  'AGRI-ENV-FORECAST',
  'AGRI-ALERT',
  'AGRI-MARKET',
  'AGRI-USER'
];

const emit = defineEmits(['enter', 'top']);
</script>

<template>
  <div class="sy">
    <figure class="sy-photo">
      <img src="/media/vertical-farm.jpg" alt="LED 补光的垂直农场" loading="lazy" />
      <i class="sy-scrim" aria-hidden="true"></i>
    </figure>

    <div class="sy-core">
      <p class="sy-eyebrow fx" style="--d: 0">SYSTEM · 九个微服务</p>
      <h2 class="sy-word">
        <span class="mw-line"><span style="--d: 0.06">AGRI INTELLIGENCE</span></span>
      </h2>
      <p class="sy-text fx" style="--d: 0.3">
        一个可在本地跑起来的数字底座：Nacos 注册、网关鉴权、服务之间用事件解耦，
        每个模块都能单独替换，也能一起成为田间的那套系统。
      </p>

      <div class="sy-cta fx" style="--d: 0.4">
        <button type="button" class="sy-btn" @click="emit('enter')">
          进入控制台
          <i aria-hidden="true"></i>
        </button>
        <button type="button" class="sy-ghost" @click="emit('top')">回到封面</button>
      </div>
    </div>

    <div class="sy-marquee" aria-hidden="true">
      <div class="sy-track">
        <span v-for="n in 2" :key="n">
          <b v-for="s in SERVICES" :key="s + n">{{ s }}<i>·</i></b>
        </span>
      </div>
    </div>

    <footer class="sy-foot">
      <span>© 2026 AGRI INTELLIGENCE</span>
      <span class="sy-foot-mid">VUE 3 · SPRING CLOUD · NACOS · MYSQL</span>
      <span>采集 — 诊断 — 推演 — 调控</span>
    </footer>
  </div>
</template>