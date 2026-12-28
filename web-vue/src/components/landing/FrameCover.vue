<script setup>
/**
 * 第 1 帧 · 封面
 * 整屏温室实拍作为唯一视觉主角，奶油色重型字标横向压满整宽，
 * 左下简报表、右下登录卡、底部 SCROLL 胶囊，其余全部留白。
 */
import LoginCard from './LoginCard.vue';

defineProps({
  exit: { type: Number, default: 0 }
});
const emit = defineEmits(['next']);
</script>

<template>
  <div class="cv">
    <figure class="cv-photo">
      <img src="/media/field-hero.jpg" alt="温室内的叶菜种植区" />
      <i class="cv-scrim" aria-hidden="true"></i>
    </figure>

    <div class="cv-head">
      <p class="cv-kicker fx" style="--d: 0">SMART AGRICULTURE · MMXXVI</p>
      <h1 class="cv-word" aria-label="AGRI INTELLIGENCE">
        <span class="mw-line"><span style="--d: 0.1">AGRI INTELLIGENCE</span></span>
      </h1>
      <p class="cv-cn fx" style="--d: 0.3">智慧农业数字底座 · 采集 / 诊断 / 推演 / 调控</p>
    </div>

    <div class="cv-body">
      <article class="cv-brief fx" style="--d: 0.42">
        <p class="cv-brief-lead">把田野<br />变成数据。</p>
        <i class="cv-hair" aria-hidden="true"></i>
        <p class="cv-brief-text">
          九个微服务围绕同一条闭环协作：环境数据实时采集、胁迫损伤累积评估、未来 24 小时环境推演与设备联动一体化。
        </p>
        <ul class="cv-chips">
          <li><b>09</b><span>SERVICES</span></li>
          <li><b>60</b><span>SEC / SAMPLE</span></li>
          <li><b>24</b><span>HOUR / FORECAST</span></li>
        </ul>
      </article>

      <LoginCard :exit="exit" />
    </div>

    <button type="button" class="cv-scroll" aria-label="向下滚动查看下一章" @click="emit('next')">
      <i class="cv-scroll-dot" aria-hidden="true"><span></span></i>
      <span>SCROLL TO CONTINUE</span>
    </button>

    <span class="cv-side" aria-hidden="true">AGRI × MODEL · 2026</span>
  </div>
</template>