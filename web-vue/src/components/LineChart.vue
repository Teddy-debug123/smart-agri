<script setup>
// 折线图：近 N 日某指标日均值（纯 canvas 手绘，带从左往右的绘制动画）
import { ref, watch, onMounted, onUnmounted } from 'vue';

const props = defineProps({
  points: { type: Array, default: () => [] },
  metric: { type: String, default: '' }
});

const canvas = ref(null);
let observer = null;
let raf = 0;
let progress = 1;

function draw(p = progress) {
  const cv = canvas.value;
  if (!cv) return;
  const dpr = window.devicePixelRatio || 1;
  const w = cv.clientWidth || 600;
  const h = 220;
  cv.width = w * dpr;
  cv.height = h * dpr;
  const ctx = cv.getContext('2d');
  ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
  ctx.clearRect(0, 0, w, h);

  const points = props.points || [];
  if (!points.length) {
    ctx.fillStyle = '#728378';
    ctx.font = '13px sans-serif';
    ctx.fillText('暂无数据', 20, h / 2);
    return;
  }

  const pad = { l: 44, r: 16, t: 18, b: 28 };
  const vals = points.map((pt) => Number(pt.avgValue));
  const max = Math.max(...vals) * 1.1;
  const min = Math.min(...vals) * 0.9;
  const x = (i) => pad.l + (w - pad.l - pad.r) * (points.length === 1 ? 0.5 : i / (points.length - 1));
  const y = (v) => h - pad.b - (h - pad.t - pad.b) * ((v - min) / Math.max(max - min, 0.001));

  // 网格与刻度
  ctx.strokeStyle = '#e9efe9';
  ctx.lineWidth = 1;
  for (let i = 0; i <= 4; i++) {
    const yy = pad.t + ((h - pad.t - pad.b) * i) / 4;
    ctx.beginPath();
    ctx.moveTo(pad.l, yy);
    ctx.lineTo(w - pad.r, yy);
    ctx.stroke();
    ctx.fillStyle = '#728378';
    ctx.font = '11px sans-serif';
    const v = max - ((max - min) * i) / 4;
    ctx.fillText(v.toFixed(0), 6, yy + 4);
  }

  // 折线、数据点、日期：裁剪出“已经画到”的宽度，形成从左往右生长
  ctx.save();
  ctx.beginPath();
  ctx.rect(pad.l - 8, 0, (w - pad.l - pad.r) * Math.max(p, 0) + 10, h);
  ctx.clip();

  ctx.strokeStyle = '#1f7a52';
  ctx.lineWidth = 2;
  ctx.lineJoin = 'round';
  ctx.beginPath();
  points.forEach((pt, i) => {
    const px = x(i);
    const py = y(Number(pt.avgValue));
    i ? ctx.lineTo(px, py) : ctx.moveTo(px, py);
  });
  ctx.stroke();

  points.forEach((pt, i) => {
    const px = x(i);
    const py = y(Number(pt.avgValue));
    ctx.beginPath();
    ctx.arc(px, py, 3.2, 0, Math.PI * 2);
    ctx.fillStyle = '#fff';
    ctx.fill();
    ctx.strokeStyle = '#1f7a52';
    ctx.lineWidth = 2;
    ctx.stroke();
  });

  ctx.restore();

  // 日期标签不参与裁剪，避免首尾被切掉
  points.forEach((pt, i) => {
    const px = x(i);
    if (px / w > Math.max(p, 0)) return;
    ctx.fillStyle = '#728378';
    ctx.font = '11px sans-serif';
    const label = pt.day;
    const tw = ctx.measureText(label).width;
    ctx.fillText(label, Math.min(Math.max(px - tw / 2, 2), w - tw - 2), h - 10);
  });

  ctx.fillStyle = '#16241d';
  ctx.font = '12px sans-serif';
  ctx.fillText(`${props.metric} 日均值`, pad.l, 12);
}

function play() {
  if (raf) cancelAnimationFrame(raf);
  raf = 0;
  progress = 1;
  if (!props.points?.length || window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
    draw(1);
    return;
  }
  const duration = 760;
  const startedAt = performance.now();
  const step = (now) => {
    const q = Math.min(1, (now - startedAt) / duration);
    progress = 1 - Math.pow(1 - q, 3);
    draw(progress);
    raf = q < 1 ? requestAnimationFrame(step) : 0;
  };
  progress = 0;
  draw(0);
  raf = requestAnimationFrame(step);
}

onMounted(() => {
  play();
  // 容器宽度变化时重绘（侧边栏折叠 / 窗口缩放），不重播动画
  if (window.ResizeObserver && canvas.value) {
    observer = new ResizeObserver(() => draw());
    observer.observe(canvas.value.parentElement);
  }
});

onUnmounted(() => {
  if (observer) observer.disconnect();
  if (raf) cancelAnimationFrame(raf);
});

watch(() => [props.points, props.metric], play, { deep: true });
</script>

<template>
  <canvas ref="canvas" width="1000" height="220"></canvas>
</template>
