<script setup>
/**
 * 第 4 帧 · 诊断
 * 一整屏土壤与探头的微距，压暗后居中排版；下方一枚奶油色"仪表标签"，读数是唯一的主角。
 */
</script>

<template>
  <div class="dg">
    <figure class="dg-photo">
      <img src="/media/soil-sprout.jpg" alt="土壤中刚破土的幼苗微距" />
      <i class="dg-scrim" aria-hidden="true"></i>
    </figure>

    <div class="dg-core">
      <p class="dg-eyebrow fx" style="--d: 0">DIAGNOSE · AI 胁迫诊断</p>
      <h2 class="dg-title">
        <span class="mw-line"><span style="--d: 0.06">STRESS,</span></span>
        <span class="mw-line"><span style="--d: 0.14">MEASURED.</span></span>
      </h2>
      <p class="dg-text fx" style="--d: 0.28">
        高温、干旱、盐分与病害被折算成同一套剂量单位，累积损伤曲线随每次采样回流实时重算，
        而不是等到叶片发黄才被看见。
      </p>

      <figure class="dg-meter fx" style="--d: 0.38">
        <figcaption>
          <span>STRESS DOSE · 累积剂量</span>
          <b>0.62</b>
        </figcaption>
        <svg viewBox="0 0 320 68" preserveAspectRatio="none" aria-hidden="true">
          <path class="dg-grid" d="M0 22h320M0 46h320" />
          <path
            class="dg-line"
            pathLength="1"
            d="M0 58C26 55 40 40 62 41s26 15 48 11 30-27 52-30 28 13 50 10 30-25 52-26 32 12 56 5"
          />
        </svg>
        <div class="dg-meter-foot">
          <span>THRESHOLD 0.45</span>
          <span>WINDOW 24 H</span>
        </div>
      </figure>
    </div>
  </div>
</template>