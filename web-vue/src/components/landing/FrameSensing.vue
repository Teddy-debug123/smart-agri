<script setup>
/**
 * 第 3 帧 · 感知
 * 整屏航拍垄行，居中一枚大标题 + 三枚奶油色数据胶囊，像标签一样贴在实拍上。
 */
const CHIPS = [
  { k: 'SAMPLE RATE', v: '60', u: 's' },
  { k: 'FACTORS', v: '05', u: '类' },
  { k: 'AERIAL GRID', v: '0.3', u: 'm/px' }
];
</script>

<template>
  <div class="se">
    <figure class="se-photo">
      <img src="/media/field-drone.jpg" alt="无人机航拍的农田垄行" />
      <i class="se-scrim" aria-hidden="true"></i>
    </figure>

    <div class="se-core">
      <p class="se-eyebrow fx" style="--d: 0"><i class="se-live" aria-hidden="true"></i>SENSING · 万物传感网络</p>
      <h2 class="se-title">
        <span class="mw-line"><span style="--d: 0.06">EVERY LEAF</span></span>
        <span class="mw-line"><span style="--d: 0.14">REPORTS IN.</span></span>
      </h2>
      <p class="se-text fx" style="--d: 0.3">
        风机、探头、气象站与航拍在同一张图上对齐：风速、温度、光照、湿度与土壤含水率，每 60 秒同步一次。
      </p>

      <ul class="se-chips">
        <li v-for="(c, i) in CHIPS" :key="c.k" class="fx" :style="{ '--d': 0.4 + i * 0.09 }">
          <span>{{ c.k }}</span>
          <p><b>{{ c.v }}</b><em>{{ c.u }}</em></p>
        </li>
      </ul>
    </div>
  </div>
</template>