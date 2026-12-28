<script setup>
/**
 * 第 5 帧 · 调控
 * 左半屏滴灌微距，右半屏一张奶油纸面：标题、说明与四条设备执行行。
 */
const DEVICES = [
  { n: '风机', en: 'FAN', s: 'ON', q: '04 / 06' },
  { n: '湿帘', en: 'WET PAD', s: 'ON', q: '02 / 02' },
  { n: '滴灌阀', en: 'DRIP VALVE', s: 'RUN', q: '08 / 12' },
  { n: '补光灯', en: 'LED', s: 'OFF', q: '00 / 08' }
];
</script>

<template>
  <div class="ac">
    <figure class="ac-photo">
      <img src="/media/field-farmer.jpg" alt="田间移栽作业" />
      <i class="ac-scrim" aria-hidden="true"></i>
      <figcaption class="ac-cap fx" style="--d: 0.5">FIELD OPERATION · 09:24 · 03 ACTIONS RUNNING</figcaption>
    </figure>

    <div class="ac-info">
      <p class="ac-eyebrow fx" style="--d: 0">ACTUATION · 设备联动</p>
      <h2 class="ac-title">
        <span class="mw-line"><span style="--d: 0.06">CLOSE THE</span></span>
        <span class="mw-line"><span style="--d: 0.14">LOOP.</span></span>
      </h2>
      <p class="ac-text fx" style="--d: 0.26">
        推演结论直接变成指令：超过阈值就开风机、拉湿帘、启滴灌，动作与回执在同一条时间线上留痕。
      </p>

      <ul class="ac-list">
        <li v-for="(d, i) in DEVICES" :key="d.en" class="fx" :style="{ '--d': 0.34 + i * 0.07 }">
          <span class="ac-dev">{{ d.n }}<em>{{ d.en }}</em></span>
          <span class="ac-state" :class="{ off: d.s === 'OFF' }">{{ d.s }}</span>
          <span class="ac-qty">{{ d.q }}</span>
        </li>
      </ul>

      <button type="button" class="ac-cta fx" style="--d: 0.66">
        RUN 03 ACTIONS
        <i aria-hidden="true"></i>
      </button>
    </div>
  </div>
</template>