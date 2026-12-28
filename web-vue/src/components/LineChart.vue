<script setup>
/**
 * 折线图：近 N 日某指标日均值
 * 纯 canvas 绘制，带弹簧驱动的从左往右生长动画，随深浅主题切换配色，支持 hover 读数。
 */
import { computed, onMounted, onUnmounted, reactive, ref, watch } from 'vue';
import { createManagedSpring, motion } from '../motion/manager';
import { clamp } from '../motion/spring';

const props = defineProps({
  points: { type: Array, default: () => [] },
  metric: { type: String, default: '' },
  height: { type: Number, default: 230 }
});

const wrap = ref(null);
const canvas = ref(null);
const hoverIndex = ref(-1);
const hoverPos = reactive({ x: 0, y: 0 });
let observer = null;
let spring = null;
let progress = 1;
let hits = [];

function css(name, fallback) {
  if (typeof window === 'undefined') return fallback;
  const v = getComputedStyle(document.documentElement).getPropertyValue(name).trim();
  return v || fallback;
}

function draw(p = progress) {
  const cv = canvas.value;
  if (!cv) return;
  const dpr = window.devicePixelRatio || 1;
  const w = cv.clientWidth || 600;
  const h = props.height;
  cv.width = w * dpr;
  cv.height = h * dpr;
  const ctx = cv.getContext('2d');
  ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
  ctx.clearRect(0, 0, w, h);

  const points = props.points || [];
  hits = [];
  const ink = css('--ink', '#14231b');
  const muted = css('--muted', '#74827a');
  const grid = css('--line-soft', '#edf1ed');
  const brand = css('--brand', '#2d7a5b');
  const accent = css('--accent', '#7aa88c');
  const surface = css('--surface-solid', '#ffffff');

  ctx.font = '11px "PingFang SC", "Microsoft YaHei", sans-serif';

  if (!points.length) {
    ctx.fillStyle = muted;
    ctx.font = '13px "PingFang SC", sans-serif';
    ctx.fillText('暂无数据', 20, h / 2);
    return;
  }

  const pad = { l: 46, r: 20, t: 28, b: 30 };
  const vals = points.map((pt) => Number(pt.avgValue));
  const rawMax = Math.max(...vals);
  const rawMin = Math.min(...vals);
  const span = rawMax - rawMin || Math.max(1, rawMax * 0.12);
  const max = rawMax + span * 0.18;
  const min = Math.max(0, rawMin - span * 0.18);
  const x = (i) => pad.l + (w - pad.l - pad.r) * (points.length === 1 ? 0.5 : i / (points.length - 1));
  const y = (v) => h - pad.b - (h - pad.t - pad.b) * ((v - min) / Math.max(max - min, 0.001));

  // 网格与 Y 轴刻度
  for (let i = 0; i <= 4; i++) {
    const yy = pad.t + ((h - pad.t - pad.b) * i) / 4;
    ctx.strokeStyle = grid;
    ctx.lineWidth = 1;
    ctx.beginPath();
    ctx.moveTo(pad.l, yy);
    ctx.lineTo(w - pad.r, yy);
    ctx.stroke();
    ctx.fillStyle = muted;
    ctx.textAlign = 'right';
    const v = max - ((max - min) * i) / 4;
    ctx.fillText(v.toFixed(v >= 1000 ? 0 : 1), pad.l - 8, yy + 4);
  }
  ctx.textAlign = 'left';

  // 计算平滑曲线路径点
  const coords = points.map((pt, i) => ({ x: x(i), y: y(Number(pt.avgValue)), pt }));
  const tracePath = () => {
    ctx.beginPath();
    coords.forEach((c, i) => {
      if (i === 0) {
        ctx.moveTo(c.x, c.y);
      } else {
        const prev = coords[i - 1];
        const cx = (prev.x + c.x) / 2;
        ctx.bezierCurveTo(cx, prev.y, cx, c.y, c.x, c.y);
      }
    });
  };

  ctx.save();
  ctx.beginPath();
  ctx.rect(pad.l - 10, 0, (w - pad.l - pad.r + 20) * clamp(p, 0, 1), h);
  ctx.clip();

  // 面积渐变
  const grad = ctx.createLinearGradient(0, pad.t, 0, h - pad.b);
  grad.addColorStop(0, hexA(brand, 0.22));
  grad.addColorStop(1, hexA(brand, 0.01));
  tracePath();
  ctx.lineTo(coords[coords.length - 1].x, h - pad.b);
  ctx.lineTo(coords[0].x, h - pad.b);
  ctx.closePath();
  ctx.fillStyle = grad;
  ctx.fill();

  // 折线
  tracePath();
  const strokeGrad = ctx.createLinearGradient(pad.l, 0, w - pad.r, 0);
  strokeGrad.addColorStop(0, accent);
  strokeGrad.addColorStop(1, brand);
  ctx.strokeStyle = strokeGrad;
  ctx.lineWidth = 2.2;
  ctx.lineJoin = 'round';
  ctx.lineCap = 'round';
  ctx.stroke();

  // 数据点
  coords.forEach((c, i) => {
    const active = i === hoverIndex.value;
    ctx.beginPath();
    ctx.arc(c.x, c.y, active ? 5.5 : 3.4, 0, Math.PI * 2);
    ctx.fillStyle = surface;
    ctx.fill();
    ctx.strokeStyle = brand;
    ctx.lineWidth = active ? 2.6 : 2;
    ctx.stroke();
    if (active) {
      ctx.beginPath();
      ctx.arc(c.x, c.y, 10, 0, Math.PI * 2);
      ctx.fillStyle = hexA(brand, 0.14);
      ctx.fill();
    }
  });
  ctx.restore();

  // Hover 十字线
  if (hoverIndex.value >= 0 && coords[hoverIndex.value]) {
    const c = coords[hoverIndex.value];
    ctx.strokeStyle = hexA(brand, 0.35);
    ctx.setLineDash([3, 4]);
    ctx.beginPath();
    ctx.moveTo(c.x, pad.t - 4);
    ctx.lineTo(c.x, h - pad.b);
    ctx.stroke();
    ctx.setLineDash([]);
  }

  // 日期标签
  coords.forEach((c) => {
    hits.push(c);
    ctx.fillStyle = muted;
    const label = String(c.pt.day || '').slice(5);
    const tw = ctx.measureText(label).width;
    ctx.fillText(label, Math.min(Math.max(c.x - tw / 2, 2), w - tw - 2), h - 10);
  });

  // 标题与单位
  ctx.fillStyle = ink;
  ctx.font = '600 12px "PingFang SC", "Microsoft YaHei", sans-serif';
  ctx.fillText(`${props.metric} 日均值`, pad.l, 15);
  ctx.fillStyle = muted;
  ctx.font = '11px "PingFang SC", sans-serif';
  ctx.textAlign = 'right';
  ctx.fillText(`最新 ${Number(vals[vals.length - 1]).toFixed(1)}`, w - pad.r, 15);
  ctx.textAlign = 'left';
}

function hexA(hex, alpha) {
  const h = (hex || '#2d7a5b').replace('#', '');
  const full = h.length === 3 ? h.split('').map((c) => c + c).join('') : h;
  if (full.length < 6) return `rgba(45,122,91,${alpha})`;
  const r = parseInt(full.slice(0, 2), 16);
  const g = parseInt(full.slice(2, 4), 16);
  const b = parseInt(full.slice(4, 6), 16);
  return `rgba(${r}, ${g}, ${b}, ${alpha})`;
}

function play() {
  if (spring) {
    spring.destroy();
    spring = null;
  }
  progress = 0;
  const reduced = !motion.enabled || motion.intensity < 0.6;
  if (!props.points?.length || reduced) {
    progress = 1;
    draw(1);
    return;
  }
  draw(0);
  spring = createManagedSpring({
    from: 0,
    to: 1,
    preset: 'smooth',
    onUpdate: (v) => {
      progress = v;
      draw(v);
    }
  });
}

function onMove(e) {
  const cv = canvas.value;
  if (!cv || !hits.length) return;
  const r = cv.getBoundingClientRect();
  const mx = e.clientX - r.left;
  let best = 0;
  let dist = Infinity;
  hits.forEach((h, i) => {
    const d = Math.abs(h.x - mx);
    if (d < dist) {
      dist = d;
      best = i;
    }
  });
  hoverIndex.value = best;
  const hit = hits[best];
  hoverPos.x = hit.x;
  hoverPos.y = hit.y;
  draw(progress);
}

function onLeave() {
  if (hoverIndex.value === -1) return;
  hoverIndex.value = -1;
  draw(progress);
}

const tooltipStyle = computed(() => {
  const hit = hits[hoverIndex.value];
  if (!hit) return {};
  return { left: `${clamp(hit.x, 58, (canvas.value?.clientWidth || 600) - 58)}px`, top: `${Math.max(18, hit.y - 16)}px` };
});

const tooltipPoint = computed(() => (hoverIndex.value >= 0 ? props.points[hoverIndex.value] : null));

watch(
  () => [props.points, props.metric],
  () => {
    hoverIndex.value = -1;
    play();
  },
  { deep: true }
);
watch(
  () => motion.theme,
  () => draw(progress)
);

onMounted(() => {
  play();
  if (window.ResizeObserver && wrap.value) {
    observer = new ResizeObserver(() => draw(progress));
    observer.observe(wrap.value);
  }
});

onUnmounted(() => {
  if (observer) observer.disconnect();
  if (spring) spring.destroy();
});
</script>

<template>
  <div ref="wrap" class="line-chart" :style="{ height: `${height}px` }">
    <canvas
      ref="canvas"
      :style="{ height: `${height}px` }"
      @pointermove="onMove"
      @pointerleave="onLeave"
    ></canvas>
    <div v-if="tooltipPoint" class="chart-tip" :style="tooltipStyle">
      <span>{{ tooltipPoint.day }}</span>
      <b>{{ Number(tooltipPoint.avgValue).toFixed(1) }}</b>
    </div>
  </div>
</template>
