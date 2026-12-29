<script setup>
/**
 * 环境时序画布：历史实线 + 当前锚点 + 未来推演虚线/置信带；
 * 可选叠加「室外区域气象边界图层」：浅灰细虚线 + 半透蓝置信带 + 降雨时段灰色色块 + 大风节点风标；
 * 拖动可框选时间区间（历史触发回溯诊断，未来查看预胁迫）。
 */
import { computed, ref } from 'vue';

const props = defineProps({
  channels: { type: Array, default: () => [] },
  forecastChannels: { type: Array, default: () => [] },
  metric: { type: String, default: 'TEMP' },
  anchor: { type: String, default: '' },
  bands: { type: Array, default: () => [] },
  thresholds: { type: Object, default: () => ({}) },
  height: { type: Number, default: 320 },
  loading: { type: Boolean, default: false },
  /** 室外气象边界序列 [{ t, v }]，实线=室内真值，虚线=室外边界 */
  boundary: { type: Array, default: () => [] },
  /** 室外气象预报置信带 [{ t, lo, hi }] */
  boundaryBand: { type: Array, default: () => [] },
  /** 降雨时段 [{ start, end }]，时间轴上用浅灰色半透明块标记 */
  rainBlocks: { type: Array, default: () => [] },
  /** 大风节点 [{ t, v }]，在节点上挂小型 SF 风标 */
  windNodes: { type: Array, default: () => [] },
  boundaryLabel: { type: String, default: '室外区域气象' },
  showBoundary: { type: Boolean, default: false },
  indoorLabel: { type: String, default: '室内传感真值' }
});
const emit = defineEmits(['select']);

const W = 1000;
const PAD = { l: 48, r: 14, t: 18, b: 30 };

const root = ref(null);
const brush = ref(null);
const hover = ref(null);

function parse(t) {
  if (!t) return null;
  if (t instanceof Date) return t;
  const d = new Date(String(t).replace(' ', 'T'));
  return Number.isNaN(d.getTime()) ? null : d;
}
function fmtTime(t) {
  const d = parse(t);
  if (!d) return '—';
  return `${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`;
}
function fmtValue(v) {
  if (v == null || Number.isNaN(Number(v))) return '—';
  const n = Number(v);
  return Math.abs(n) >= 1000 ? n.toFixed(0) : n.toFixed(1);
}

const channel = computed(() => (props.channels || []).find((c) => c.metricCode === props.metric) || null);
const forecast = computed(() => (props.forecastChannels || []).find((c) => c.metricCode === props.metric) || null);

const historyPoints = computed(() =>
  (channel.value?.points || [])
    .map((p) => ({ t: parse(p.t), v: Number(p.v) }))
    .filter((p) => p.t && Number.isFinite(p.v))
);

const forecastPoints = computed(() =>
  (forecast.value?.points || [])
    .map((p) => ({ t: parse(p.time), v: Number(p.value), lo: Number(p.lowerBound), hi: Number(p.upperBound) }))
    .filter((p) => p.t && Number.isFinite(p.v))
);

/** 室外边界：只有开关打开且该指标存在室外对应量时才参与绘制 */
const boundaryPoints = computed(() => {
  if (!props.showBoundary) return [];
  return (props.boundary || [])
    .map((p) => ({ t: parse(p.t), v: Number(p.v) }))
    .filter((p) => p.t && Number.isFinite(p.v));
});

const boundaryBandPoints = computed(() => {
  if (!props.showBoundary) return [];
  return (props.boundaryBand || [])
    .map((p) => ({ t: parse(p.t), lo: Number(p.lo), hi: Number(p.hi) }))
    .filter((p) => p.t && Number.isFinite(p.lo) && Number.isFinite(p.hi));
});

/** 是否任意一组数据有值：推演页没有历史通道，不能单看历史判断为空 */
const hasAnyPoints = computed(
  () => historyPoints.value.length > 0 || forecastPoints.value.length > 0 || boundaryPoints.value.length > 0
);

const domain = computed(() => {
  const times = [
    ...historyPoints.value.map((p) => p.t.getTime()),
    ...forecastPoints.value.map((p) => p.t.getTime()),
    ...boundaryPoints.value.map((p) => p.t.getTime())
  ];
  const values = [
    ...historyPoints.value.map((p) => p.v),
    ...forecastPoints.value.map((p) => p.v),
    ...boundaryPoints.value.map((p) => p.v),
    ...boundaryBandPoints.value.map((p) => p.lo),
    ...boundaryBandPoints.value.map((p) => p.hi)
  ];
  if (!times.length) return null;
  let minV = Math.min(...values);
  let maxV = Math.max(...values);
  const spanV = maxV - minV || Math.abs(maxV) * 0.2 || 1;
  minV -= spanV * 0.18;
  maxV += spanV * 0.18;
  const tMin = Math.min(...times);
  const tMax = Math.max(...times);
  return { tMin, tMax: tMax === tMin ? tMin + 3600000 : tMax, minV, maxV };
});

const xScale = (t) => {
  const d = domain.value;
  if (!d) return PAD.l;
  return PAD.l + ((parse(t).getTime() - d.tMin) / (d.tMax - d.tMin)) * (W - PAD.l - PAD.r);
};
const yScale = (v) => {
  const d = domain.value;
  if (!d) return PAD.t;
  const h = props.height - PAD.t - PAD.b;
  return PAD.t + (1 - (v - d.minV) / (d.maxV - d.minV)) * h;
};

const linePath = computed(() => {
  const pts = historyPoints.value;
  if (!pts.length) return '';
  return pts.map((p, i) => `${i === 0 ? 'M' : 'L'}${xScale(p.t).toFixed(1)},${yScale(p.v).toFixed(1)}`).join(' ');
});

const areaPath = computed(() => {
  const pts = historyPoints.value;
  if (pts.length < 2) return '';
  const base = props.height - PAD.b;
  return `${linePath.value} L${xScale(pts[pts.length - 1].t).toFixed(1)},${base} L${xScale(pts[0].t).toFixed(1)},${base} Z`;
});

const forecastPath = computed(() => {
  const pts = forecastPoints.value;
  if (!pts.length) return '';
  return pts.map((p, i) => `${i === 0 ? 'M' : 'L'}${xScale(p.t).toFixed(1)},${yScale(p.v).toFixed(1)}`).join(' ');
});

const bandPath = computed(() => {
  const pts = forecastPoints.value.filter((p) => Number.isFinite(p.lo) && Number.isFinite(p.hi));
  if (pts.length < 2) return '';
  const up = pts.map((p) => `${xScale(p.t).toFixed(1)},${yScale(p.hi).toFixed(1)}`);
  const down = [...pts].reverse().map((p) => `${xScale(p.t).toFixed(1)},${yScale(p.lo).toFixed(1)}`);
  return `M${up.join(' L')} L${down.join(' L')} Z`;
});

/** 室外边界折线（浅灰细虚线） */
const boundaryPath = computed(() => {
  const pts = boundaryPoints.value;
  if (pts.length < 2) return '';
  return pts.map((p, i) => `${i === 0 ? 'M' : 'L'}${xScale(p.t).toFixed(1)},${yScale(p.v).toFixed(1)}`).join(' ');
});

/** 室外气象预报置信带（半透明蓝） */
const boundaryBandPath = computed(() => {
  const pts = boundaryBandPoints.value;
  if (pts.length < 2) return '';
  const up = pts.map((p) => `${xScale(p.t).toFixed(1)},${yScale(p.hi).toFixed(1)}`);
  const down = [...pts].reverse().map((p) => `${xScale(p.t).toFixed(1)},${yScale(p.lo).toFixed(1)}`);
  return `M${up.join(' L')} L${down.join(' L')} Z`;
});

const xTicks = computed(() => {
  const d = domain.value;
  if (!d) return [];
  return Array.from({ length: 6 }, (_, i) => {
    const t = d.tMin + ((d.tMax - d.tMin) * i) / 5;
    return { x: PAD.l + ((W - PAD.l - PAD.r) * i) / 5, label: fmtTime(new Date(t)) };
  });
});

const yTicks = computed(() => {
  const d = domain.value;
  if (!d) return [];
  return Array.from({ length: 5 }, (_, i) => {
    const v = d.minV + ((d.maxV - d.minV) * i) / 4;
    return { y: yScale(v), label: fmtValue(v) };
  });
});

/** 当前时刻锚点：优先用后端最新采集时刻 */
const anchorX = computed(() => {
  const pts = historyPoints.value;
  if (props.anchor) return xScale(props.anchor);
  return pts.length ? xScale(pts[pts.length - 1].t) : null;
});

const thresholdLines = computed(() => {
  const map = {
    TEMP: [{ key: 'HEAT', label: '高温阈值' }],
    HUMIDITY: [{ key: 'HUMID_STUFFY', label: '高湿闷棚阈值' }],
    SOIL_MOISTURE: [{ key: 'DROUGHT', label: '干旱阈值' }],
    LIGHT: [
      { key: 'HIGH_LIGHT', label: '强光阈值' },
      { key: 'LOW_LIGHT', label: '弱光阈值' }
    ]
  };
  const defs = map[props.metric] || [];
  return defs
    .map((d) => {
      const v = Number(props.thresholds[d.key]);
      if (!Number.isFinite(v) || !domain.value) return null;
      if (v < domain.value.minV || v > domain.value.maxV) return null;
      return { y: yScale(v), label: d.label, value: v };
    })
    .filter(Boolean);
});

const bandRects = computed(() => {
  if (!domain.value) return [];
  return (props.bands || [])
    .map((b) => {
      const s = parse(b.start);
      const e = parse(b.end);
      if (!s || !e) return null;
      const x1 = Math.max(PAD.l, xScale(s));
      const x2 = Math.min(W - PAD.r, xScale(e));
      if (x2 <= x1) return null;
      return { x: x1, width: Math.max(2, x2 - x1), level: b.stressLevel, type: b.stressType };
    })
    .filter(Boolean);
});

/** 降雨时段：浅灰半透明色块，只在边界图层显示时出现 */
const rainRects = computed(() => {
  if (!props.showBoundary || !domain.value) return [];
  return (props.rainBlocks || [])
    .map((b) => {
      const s = parse(b.start);
      const e = parse(b.end);
      if (!s || !e) return null;
      const x1 = Math.max(PAD.l, xScale(s));
      const x2 = Math.min(W - PAD.r, xScale(e));
      if (x2 <= x1) return null;
      return { x: x1, width: Math.max(2, x2 - x1) };
    })
    .filter(Boolean);
});

/** 大风节点：风标挂在节点上方，标记该时刻阵风偏大 */
const windMarks = computed(() => {
  if (!props.showBoundary || !domain.value) return [];
  return (props.windNodes || [])
    .map((n) => {
      const t = parse(n.t);
      if (!t) return null;
      const x = xScale(t);
      if (x < PAD.l || x > W - PAD.r) return null;
      return { x, y: PAD.t + 6, speed: Number(n.v) };
    })
    .filter(Boolean)
    .slice(0, 12);
});

function local(p) {
  const r = root.value?.getBoundingClientRect();
  if (!r) return 0;
  return ((p.clientX - r.left) / r.width) * W;
}
function timeAt(x) {
  const d = domain.value;
  if (!d) return null;
  const ratio = Math.min(1, Math.max(0, (x - PAD.l) / (W - PAD.l - PAD.r)));
  return new Date(d.tMin + ratio * (d.tMax - d.tMin));
}
function iso(d) {
  const p = (n) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}:00`;
}

function nearest(list, x) {
  let best = null;
  let bestD = Infinity;
  for (const p of list) {
    const d = Math.abs(xScale(p.t) - x);
    if (d < bestD) {
      bestD = d;
      best = p;
    }
  }
  return bestD < 40 ? best : null;
}

let drag = null;

function onDown(e) {
  if (!domain.value) return;
  drag = { from: local(e) };
  brush.value = { x1: drag.from, x2: drag.from };
  try {
    e.currentTarget.setPointerCapture(e.pointerId);
  } catch (err) {
    /* ignore */
  }
}
function onMove(e) {
  if (!domain.value) return;
  const x = local(e);
  if (drag) {
    brush.value = { x1: drag.from, x2: x };
    return;
  }
  // 悬停联动：同时读取室内真值与室外边界最近点
  const indoor = nearest(historyPoints.value, x);
  const outdoor = props.showBoundary ? nearest(boundaryPoints.value, x) : null;
  if (!indoor && !outdoor) {
    hover.value = null;
    return;
  }
  const base = indoor || outdoor;
  hover.value = {
    x: xScale(base.t),
    y: indoor ? yScale(indoor.v) : yScale(outdoor.v),
    v: indoor ? indoor.v : null,
    bv: outdoor ? outdoor.v : null,
    bt: outdoor ? outdoor.t : null,
    t: base.t
  };
}
function onUp(e) {
  if (!drag || !brush.value) return;
  const x1 = brush.value.x1;
  const x2 = brush.value.x2;
  drag = null;
  brush.value = null;
  if (Math.abs(x2 - x1) < 12) {
    return;
  }
  const a = timeAt(Math.min(x1, x2));
  const b = timeAt(Math.max(x1, x2));
  if (!a || !b) return;
  emit('select', { start: iso(a), end: iso(b), future: a.getTime() > parse(props.anchor || new Date()).getTime() });
}

/** 悬浮提示定位：按 viewBox 比例换算成百分比，靠 CSS 过渡做流体位移 */
const tipStyle = computed(() => {
  if (!hover.value) return {};
  const leftPct = Math.min(88, Math.max(12, (hover.value.x / W) * 100));
  const topPct = Math.min(84, Math.max(14, (hover.value.y / props.height) * 100));
  return { left: `${leftPct}%`, top: `${topPct}%` };
});
</script>

<template>
  <div ref="root" class="env-canvas" :class="{ 'is-loading': loading }">
    <svg
      :viewBox="`0 0 ${W} ${height}`"
      preserveAspectRatio="none"
      class="canvas-svg"
      @pointerdown="onDown"
      @pointermove="onMove"
      @pointerup="onUp"
      @pointercancel="onUp"
      @pointerleave="hover = null"
    >
      <defs>
        <linearGradient id="envFill" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0%" stop-color="var(--brand)" stop-opacity="0.18" />
          <stop offset="100%" stop-color="var(--brand)" stop-opacity="0" />
        </linearGradient>
      </defs>

      <!-- 网格 -->
      <g class="grid">
        <line v-for="(t, i) in yTicks" :key="'gy' + i" :x1="PAD.l" :x2="W - PAD.r" :y1="t.y" :y2="t.y" />
        <text v-for="(t, i) in yTicks" :key="'ty' + i" :x="PAD.l - 8" :y="t.y + 3" text-anchor="end">{{ t.label }}</text>
        <text v-for="(t, i) in xTicks" :key="'tx' + i" :x="t.x" :y="height - 8" text-anchor="middle">{{ t.label }}</text>
      </g>

      <!-- 降雨时段色块 -->
      <g class="rain-layer">
        <rect
          v-for="(r, i) in rainRects"
          :key="'rain' + i"
          :x="r.x"
          :y="PAD.t"
          :width="r.width"
          :height="height - PAD.t - PAD.b"
          class="rain-block"
        />
      </g>

      <!-- 胁迫色带 -->
      <g class="bands">
        <rect
          v-for="(b, i) in bandRects"
          :key="'band' + i"
          :x="b.x"
          :y="PAD.t"
          :width="b.width"
          :height="height - PAD.t - PAD.b"
          :class="`band-lv-${(b.level || 'LOW').toLowerCase()}`"
        />
      </g>

      <!-- 阈值线 -->
      <g class="guides">
        <line
          v-for="(g, i) in thresholdLines"
          :key="'g' + i"
          :x1="PAD.l"
          :x2="W - PAD.r"
          :y1="g.y"
          :y2="g.y"
        />
        <text v-for="(g, i) in thresholdLines" :key="'gl' + i" :x="W - PAD.r - 4" :y="g.y - 4" text-anchor="end">
          {{ g.label }} {{ fmtValue(g.value) }}
        </text>
      </g>

      <!-- 室外气象置信带与边界曲线（在室内曲线之下绘制，避免遮挡真值） -->
      <path v-if="boundaryBandPath" :d="boundaryBandPath" class="boundary-band" />
      <path v-if="boundaryPath" :d="boundaryPath" class="line-boundary" />

      <!-- 历史曲线 -->
      <path v-if="areaPath" :d="areaPath" fill="url(#envFill)" />
      <path v-if="linePath" :d="linePath" class="line-history" />

      <!-- 未来推演 -->
      <path v-if="bandPath" :d="bandPath" class="forecast-band" />
      <path v-if="forecastPath" :d="forecastPath" class="line-forecast" />

      <!-- 大风节点风标 -->
      <g v-for="(w, i) in windMarks" :key="'wind' + i" class="wind-mark">
        <line :x1="w.x" :x2="w.x" :y1="w.y + 4" :y2="w.y + 14" />
        <path :d="`M${w.x},${w.y + 4} l8,-3 l0,6 z`" class="wind-flag" />
        <text :x="w.x + 10" :y="w.y + 9">SF</text>
      </g>

      <!-- 当前锚点 -->
      <g v-if="anchorX != null">
        <line :x1="anchorX" :x2="anchorX" :y1="PAD.t" :y2="height - PAD.b" class="anchor-line" />
        <text :x="anchorX + 6" :y="PAD.t + 10" class="anchor-label">当前</text>
      </g>

      <!-- 悬停竖线与双点 -->
      <g v-if="hover">
        <line :x1="hover.x" :x2="hover.x" :y1="PAD.t" :y2="height - PAD.b" class="hover-line" />
        <circle v-if="hover.v != null" :cx="hover.x" :cy="hover.y" r="3.4" class="hover-dot" />
        <circle
          v-if="hover.bv != null"
          :cx="xScale(hover.bt)"
          :cy="yScale(hover.bv)"
          r="3"
          class="hover-dot-outdoor"
        />
      </g>

      <!-- 框选 -->
      <rect
        v-if="brush"
        :x="Math.min(brush.x1, brush.x2)"
        :y="PAD.t"
        :width="Math.abs(brush.x2 - brush.x1)"
        :height="height - PAD.t - PAD.b"
        class="brush"
      />
    </svg>

    <!-- 联动 tooltip：室内真值与室外边界同屏读数，位置随锚点流体位移 -->
    <div v-if="hover" class="canvas-tip" :style="tipStyle">
      <b>{{ fmtTime(hover.t) }}</b>
      <span v-if="hover.v != null" class="tip-row tip-indoor">
        <i></i>{{ indoorLabel }} {{ fmtValue(hover.v) }}
      </span>
      <span v-if="hover.bv != null" class="tip-row tip-outdoor">
        <i></i>{{ boundaryLabel }} {{ fmtValue(hover.bv) }}
      </span>
    </div>

    <div v-if="loading" class="canvas-loading"><span class="spinner"></span> 正在装载时序…</div>
    <!-- 只有三组数据全部为空才提示：仅推演页没有历史通道，不能因此判定为「无数据」 -->
    <div v-if="!loading && !hasAnyPoints" class="canvas-empty">当前窗口暂无曲线数据，请先同步采集或切换地块</div>
    <div class="canvas-legend">
      <span class="lg lg-indoor"><i></i>{{ indoorLabel }}</span>
      <span v-if="showBoundary && boundaryPoints.length" class="lg lg-outdoor"><i></i>{{ boundaryLabel }}</span>
      <span v-if="showBoundary && boundaryBandPoints.length" class="lg lg-band"><i></i>气象预报区间</span>
      <span v-if="showBoundary && rainRects.length" class="lg lg-rain"><i></i>降雨时段</span>
      <span v-if="showBoundary && windMarks.length" class="lg lg-wind"><i></i>大风节点 SF</span>
      <span v-if="showBoundary && !boundaryPoints.length" class="lg lg-none">当前指标无室外对应量</span>
    </div>
    <div class="canvas-hint">拖动可框选时间区间：历史区间触发回溯诊断，预报区间查看预胁迫预判</div>
  </div>
</template>

<style scoped>
.env-canvas {
  position: relative;
  width: 100%;
}
.canvas-svg {
  display: block;
  width: 100%;
  height: auto;
  touch-action: none;
  cursor: crosshair;
}
.grid line {
  stroke: var(--line-soft);
  stroke-width: 1;
}
.grid text {
  fill: var(--faint);
  font-size: 10px;
  font-family: var(--font-num);
}
.line-history {
  fill: none;
  stroke: var(--brand);
  stroke-width: 1.9;
  stroke-linejoin: round;
  stroke-linecap: round;
}
.line-forecast {
  fill: none;
  stroke: var(--blue);
  stroke-width: 1.8;
  stroke-dasharray: 5 5;
}
.forecast-band {
  fill: var(--blue);
  opacity: 0.12;
}
/* 室外气象边界：浅灰细虚线 + 半透明蓝置信带 */
.line-boundary {
  fill: none;
  stroke: var(--muted);
  stroke-width: 1.2;
  stroke-dasharray: 2 3.4;
  opacity: 0.72;
  stroke-linecap: round;
}
.boundary-band {
  fill: var(--blue);
  opacity: 0.1;
}
.rain-block {
  fill: #8d9a92;
  opacity: 0.14;
}
.wind-mark line {
  stroke: var(--muted);
  stroke-width: 1;
  opacity: 0.65;
}
.wind-flag {
  fill: var(--muted);
  opacity: 0.7;
}
.wind-mark text {
  fill: var(--muted);
  font-size: 7.5px;
  font-weight: 700;
  letter-spacing: 0.04em;
}
.anchor-line {
  stroke: var(--ink);
  stroke-width: 1;
  stroke-dasharray: 3 4;
  opacity: 0.5;
}
.anchor-label {
  fill: var(--muted);
  font-size: 9.5px;
}
.guides line {
  stroke: var(--amber);
  stroke-width: 1;
  stroke-dasharray: 2 5;
  opacity: 0.55;
}
.guides text {
  fill: var(--amber);
  font-size: 9px;
}
.band-lv-low {
  fill: var(--amber);
  opacity: 0.08;
}
.band-lv-medium {
  fill: var(--warn);
  opacity: 0.13;
}
.band-lv-high {
  fill: var(--danger);
  opacity: 0.16;
}
.hover-line {
  stroke: var(--line-strong);
  stroke-width: 1;
}
.hover-dot {
  fill: var(--brand);
  stroke: #fff;
  stroke-width: 1.4;
}
.hover-dot-outdoor {
  fill: var(--muted);
  stroke: #fff;
  stroke-width: 1.2;
}
.brush {
  fill: var(--brand);
  opacity: 0.14;
  stroke: var(--brand);
  stroke-dasharray: 3 3;
}
.canvas-tip {
  position: absolute;
  transform: translate(-50%, -118%);
  pointer-events: none;
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 6px 9px;
  border-radius: 9px;
  border: 1px solid var(--line-soft);
  background: rgba(251, 252, 249, 0.94);
  backdrop-filter: blur(10px);
  box-shadow: var(--shadow-md);
  font-size: 10px;
  color: var(--text);
  white-space: nowrap;
  transition: left 0.13s linear, top 0.13s linear;
  z-index: 3;
}
[data-theme='dark'] .canvas-tip {
  background: rgba(18, 29, 23, 0.94);
}
.canvas-tip b {
  font-family: var(--font-num);
  font-size: 10.5px;
  color: var(--ink);
}
.tip-row {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-family: var(--font-num);
}
.tip-row i {
  width: 7px;
  height: 2px;
  border-radius: 2px;
  background: var(--brand);
}
.tip-outdoor i {
  background: var(--muted);
  height: 1px;
}
.canvas-legend {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 6px;
  font-size: 9.5px;
  color: var(--faint);
}
.canvas-legend .lg {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}
.canvas-legend .lg i {
  width: 12px;
  height: 2px;
  border-radius: 2px;
  background: var(--brand);
}
.canvas-legend .lg-outdoor i {
  background: var(--muted);
  height: 1px;
}
.canvas-legend .lg-band i {
  height: 7px;
  background: var(--blue);
  opacity: 0.25;
  border-radius: 2px;
}
.canvas-legend .lg-rain i {
  height: 7px;
  background: #8d9a92;
  opacity: 0.3;
  border-radius: 2px;
}
.canvas-legend .lg-wind i {
  height: 7px;
  background: var(--muted);
  opacity: 0.45;
  border-radius: 2px;
}
.canvas-loading,
.canvas-empty {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  font-size: 12px;
  color: var(--muted);
  background: rgba(251, 252, 249, 0.6);
  backdrop-filter: blur(2px);
}
/* 空状态不铺满、不蒙层：避免把已画好的曲线一起冲淡 */
.canvas-empty {
  inset: auto;
  top: 50%;
  left: 50%;
  transform: translate(-50%, -50%);
  padding: 7px 14px;
  border-radius: 999px;
  border: 1px solid var(--line-soft);
  background: var(--surface);
  backdrop-filter: blur(6px);
  box-shadow: var(--shadow-sm);
  white-space: nowrap;
}
.canvas-hint {
  margin-top: 4px;
  font-size: 10.5px;
  color: var(--faint);
}
</style>