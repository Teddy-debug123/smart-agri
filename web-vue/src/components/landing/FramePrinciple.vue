<script setup>
/**
 * 第 2 帧 · 运行原理
 * 纸面帧（浅色=奶油纸 / 深色=近黑），一张微距叶面居中，左重字、右正文，四周大量留白。
 */
const STEPS = ['SENSE', 'THINK', 'ACT'];
</script>

<template>
  <div class="pr">
    <span class="pr-idx" aria-hidden="true">02</span>

    <div class="pr-stage">
      <div class="pr-left">
        <p class="pr-eyebrow fx" style="--d: 0">OPERATING PRINCIPLE</p>
        <h2 class="pr-title">
          <span class="mw-line"><span style="--d: 0.08">NOT A</span></span>
          <span class="mw-line"><span style="--d: 0.16">DASHBOARD.</span></span>
        </h2>
        <p class="pr-sub fx" style="--d: 0.36">它不是一块看板，<br />是一套会自己动手的系统。</p>
      </div>

      <figure class="pr-photo fx" style="--d: 0.2">
        <img src="/media/leaf-drops.jpg" alt="叶片上的水珠微距" />
      </figure>

      <div class="pr-right">
        <p class="pr-text fx" style="--d: 0.3">
          报表只是副产品。真正被生产出来的，是每一次采样之后的判断、每一份损伤之后的剂量，以及每一条推演结论落到田间的那个动作。
        </p>
        <i class="pr-hair fx" style="--d: 0.4" aria-hidden="true"></i>
        <ol class="pr-steps">
          <li v-for="(s, i) in STEPS" :key="s" class="fx" :style="{ '--d': 0.46 + i * 0.08 }">
            <b>0{{ i + 1 }}</b>
            <span>{{ s }}</span>
          </li>
        </ol>
      </div>
    </div>
  </div>
</template>