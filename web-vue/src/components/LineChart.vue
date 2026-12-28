<script setup>
// 折线图：近 N 日某指标日均值（纯 canvas 手绘，无图表库依赖）
import { ref, watch, onMounted, onUnmounted } from 'vue';

const props = defineProps({
  points: { type: Array, default: () => [] },
  metric: { type: String, default: '' }
});

const canvas = ref(null);
let observer = null;

function draw() {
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
    ctx.fillStyle = '#6b7f74';
    ctx.font = '13px sans-serif';
    ctx.fillText('暂无数据', 20, h / 2);
    return;
  }

  const pad = { l: 44, r: 16, t: 18, b: 28 };
  const vals = points.map((p) => Number(p.avgValue));
  const max = Math.max(...vals) * 1.1;
  const min = Math.min(...vals) * 0.9;
  const x = (i) => pad.l + (w - pad.l - pad.r) * (points.length === 1 ? 0.5 : i / (points.length - 1));
  const y = (v) => h - pad.b - (h - pad.t - pad.b) * ((v - min) / Math.max(max - min, 0.001));

  // 网格与刻度
  ctx.strokeStyle = '#e2e8e0';
  ctx.lineWidth = 1;
  for (let i = 0; i <= 4; i++) {
    const yy = pad.t + ((h - pad.t - pad.b) * i) / 4;
    ctx.beginPath();
    ctx.moveTo(pad.l, yy);
    ctx.lineTo(w - pad.r, yy);
    ctx.stroke();
    ctx.fillStyle = '#6b7f74';
    ctx.font = '11px sans-serif';
    const v = max - ((max - min) * i) / 4;
    ctx.fillText(v.toFixed(0), 6, yy + 4);
  }

  // 折线
  ctx.strokeStyle = '#2f7d4f';
  ctx.lineWidth = 2;
  ctx.beginPath();
  points.forEach((p, i) => {
    const px = x(i);
    const py = y(Number(p.avgValue));
    i ? ctx.lineTo(px, py) : ctx.moveTo(px, py);
  });
  ctx.stroke();

  // 数据点与日期
  points.forEach((p, i) => {
    const px = x(i);
    const py = y(Number(p.avgValue));
    ctx.beginPath();
    ctx.arc(px, py, 3.2, 0, Math.PI * 2);
    ctx.fillStyle = '#fff';
    ctx.fill();
    ctx.strokeStyle = '#2f7d4f';
    ctx.lineWidth = 2;
    ctx.stroke();
    ctx.fillStyle = '#6b7f74';
    ctx.font = '11px sans-serif';
    ctx.fillText(p.day, px - 14, h - 10);
  });

  ctx.fillStyle = '#22312a';
  ctx.font = '12px sans-serif';
  ctx.fillText(`${props.metric} 日均值`, pad.l, 12);
}

onMounted(() => {
  draw();
  // 容器宽度变化时重绘（侧边栏折叠 / 窗口缩放）
  if (window.ResizeObserver && canvas.value) {
    observer = new ResizeObserver(draw);
    observer.observe(canvas.value.parentElement);
  }
});

onUnmounted(() => observer && observer.disconnect());

watch(() => [props.points, props.metric], draw, { deep: true });
</script>

<template>
  <canvas ref="canvas" width="1000" height="220"></canvas>
</template>
