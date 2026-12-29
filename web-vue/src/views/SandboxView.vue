<script setup>
/**
 * 沙盒推演：自定义地区 / 时间段 / 数值序列，直接调用推演与胁迫诊断接口。
 * 结果不落库、不依赖真实设备，仅用于演示与参数试算（SIMULATED）。
 */
import { computed, onMounted, ref } from 'vue';
import PageHead from '../components/PageHead.vue';
import Icon from '../components/Icon.vue';
import * as api from '../api';
import { useToast } from '../composables/useToast';
import { ensureAuth } from '../composables/useAuth';

const { toast } = useToast();

const METRICS = [
  { code: 'TEMP', name: '温度', unit: '℃', icon: 'thermometer' },
  { code: 'HUMIDITY', name: '湿度', unit: '%', icon: 'drop' },
  { code: 'SOIL_MOISTURE', name: '土壤湿度', unit: '%', icon: 'drop' },
  { code: 'LIGHT', name: '光照', unit: 'lux', icon: 'sun' }
];
const LEVEL_TEXT = { NONE: '正常', LOW: '轻度', MEDIUM: '中度', HIGH: '重度' };
const LEVEL_TONE = { NONE: 'ok', LOW: 'watch', MEDIUM: 'warn', HIGH: 'danger' };
const TYPE_TEXT = {
  HEAT: '高温',
  DROUGHT: '干旱',
  HIGH_LIGHT: '强光',
  LOW_LIGHT: '弱光',
  HUMID_STUFFY: '高湿闷棚'
};
const ROOT_TEXT = {
  NATURAL_WEATHER: '自然天气导致',
  DEVICE_INACTIVE: '调控设备未动作',
  MIXED: '天气与设备叠加',
  UNKNOWN: '待人工核实'
};

/** 地区与窗口：数值序列全部由 agri-meteo 区域气象换算生成，再允许局部手改注入 */
const REGION_DEFAULT = '山东 青岛 黄岛';

const STAGE_OPTIONS = ['苗期', '开花期', '结果期'];

const regionKeyword = ref(REGION_DEFAULT);
const spot = ref(null);
const windowHours = ref(24);
const loading = ref(false);
const editedCells = ref({});
const horizon = ref(24);
const cropName = ref('番茄');
const growthStage = ref('结果期');
const rows = ref([]);
const metric = ref('TEMP');
const running = ref(false);
const forecast = ref(null);
const diagnosis = ref(null);

const spotLabel = computed(() => {
  const s = spot.value;
  if (!s) return '未选择地区';
  return s.district ? `${s.city} · ${s.district}` : s.city;
});
const signature = computed(() => {
  const s = spot.value;
  return s ? `${spotLabel.value} · ${s.lat.toFixed(2)}°N ${s.lon.toFixed(2)}°E` : '未选择地区';
});
/** 已人工注入的单元格数量：气象边界段与人为注入段要能区分 */
const injectedCount = computed(() => Object.keys(editedCells.value).length);
const degradeText = computed(() => {
  if (!forecast.value) return '未运行';
  return forecast.value.degrade
    ? '推演服务未接外置气象 API，按注入序列做本地趋势外推'
    : '含外部气象修正';
});

function pad2(n) {
  return String(n).padStart(2, '0');
}
function fmtHM(d) {
  return `${pad2(d.getHours())}:${pad2(d.getMinutes())}`;
}
function fmtValue(v) {
  const n = Number(v);
  if (!Number.isFinite(n)) return '—';
  return Math.abs(n) >= 1000 ? n.toFixed(0) : n.toFixed(1);
}

/** 从 agri-meteo 拉取区域气象，换算成四类指标基准曲线（即「气象边界段」） */
async function generate() {
  if (loading.value) return;
  loading.value = true;
  try {
    const hits = await api.meteoResolve({ q: regionKeyword.value });
    const s = (hits || [])[0];
    if (!s) throw new Error('未匹配到该地区');
    spot.value = s;
    const fs = await api.meteoFieldSeries({
      regionCode: s.regionCode,
      district: s.district,
      lat: s.lat,
      lon: s.lon,
      hours: windowHours.value
    });
    rows.value = (fs.rows || []).map((r) => ({
      time: r.time,
      TEMP: r.temp,
      HUMIDITY: r.humidity,
      SOIL_MOISTURE: r.soilMoisture,
      LIGHT: r.light,
      precip: r.precip,
      wind: r.windSpeed
    }));
    editedCells.value = {};
    toast(`已按 ${spotLabel.value} 区域气象生成 ${rows.value.length} 个整点样本`, 'success');
  } catch (e) {
    toast('气象样本生成失败：' + e.message, 'error');
  } finally {
    loading.value = false;
  }
}

/** 手改后标记为「人为注入」，与气象边界段区分 */
function markEdited(row, code) {
  editedCells.value = { ...editedCells.value, [`${row.time}|${code}`]: true };
}
function isEditedCell(row, code) {
  return !!editedCells.value[`${row.time}|${code}`];
}
function isEditedRow(row) {
  return METRICS.some((m) => isEditedCell(row, m.code));
}

/** 把表格行摊平成接口需要的样本序列 */
function buildSamples() {
  const list = [];
  rows.value.forEach((row) => {
    METRICS.forEach((m) => {
      list.push({ time: row.time, metricCode: m.code, value: Number(row[m.code]) });
    });
  });
  return list;
}

function forecastPayload() {
  const s = spot.value;
  return {
    anchor: rows.value.length ? rows.value[rows.value.length - 1].time : '',
    horizonHours: horizon.value,
    greenhouse: false,
    region: { name: spotLabel.value, lat: s?.lat || 0, lon: s?.lon || 0 },
    crop: { name: cropName.value, stage: growthStage.value },
    samples: buildSamples()
  };
}

function diagnosePayload() {
  return {
    greenhouse: false,
    cropName: cropName.value,
    growthStage: growthStage.value,
    samples: buildSamples()
  };
}

async function run() {
  if (running.value) return;
  if (!ensureAuth('运行沙盒推演与诊断')) return;
  running.value = true;
  try {
    const [fc, dx] = await Promise.all([
      api.simulateForecast(forecastPayload()),
      api.adhocDiagnose(diagnosePayload())
    ]);
    forecast.value = fc;
    diagnosis.value = dx;
    const hit = dx && dx.stressLevel && dx.stressLevel !== 'NONE';
    toast(hit ? `沙盒诊断完成：${TYPE_TEXT[dx.dominantType] || '环境'}${LEVEL_TEXT[dx.stressLevel]}胁迫` : '沙盒运行完成：窗口内未形成胁迫', hit ? 'warn' : 'success');
  } catch (e) {
    toast('沙盒运行失败：' + e.message, 'error');
  } finally {
    running.value = false;
  }
}

async function exportJson() {
  const text = JSON.stringify({ forecast: forecastPayload(), diagnose: diagnosePayload() }, null, 2);
  try {
    await navigator.clipboard.writeText(text);
    toast('当前输入已复制为 JSON', 'success');
  } catch (e) {
    toast('剪贴板不可用，请从控制台复制', 'error');
    console.log(text);
  }
}

/** 推演曲线：SVG 折线，虚线表示模拟结果 */
const chart = computed(() => {
  const list = (forecast.value?.channels || {})[metric.value] || [];
  const pts = list
    .map((p) => ({ t: new Date(String(p.time).replace(' ', 'T')), v: Number(p.value) }))
    .filter((p) => !Number.isNaN(p.t.getTime()) && Number.isFinite(p.v));
  if (!pts.length) return null;
  const W = 1000;
  const H = 300;
  const PAD = { l: 54, r: 18, t: 26, b: 30 };
  const vals = pts.map((p) => p.v);
  let min = Math.min(...vals);
  let max = Math.max(...vals);
  const span = max - min || Math.abs(max) * 0.2 || 1;
  min -= span * 0.15;
  max += span * 0.15;
  const tMin = pts[0].t.getTime();
  const tMax = pts[pts.length - 1].t.getTime() || tMin + 1;
  const x = (t) => PAD.l + ((t - tMin) / (tMax - tMin || 1)) * (W - PAD.l - PAD.r);
  const y = (v) => PAD.t + (1 - (v - min) / (max - min || 1)) * (H - PAD.t - PAD.b);
  const path = pts
    .map((p, i) => `${i === 0 ? 'M' : 'L'}${x(p.t.getTime()).toFixed(1)},${y(p.v).toFixed(1)}`)
    .join(' ');
  const yTicks = Array.from({ length: 5 }, (_, i) => {
    const v = min + ((max - min) * i) / 4;
    return { y: y(v), label: fmtValue(v) };
  });
  const xTicks = Array.from({ length: 6 }, (_, i) => {
    const t = new Date(tMin + ((tMax - tMin) * i) / 5);
    return { x: PAD.l + ((W - PAD.l - PAD.r) * i) / 5, label: fmtHM(t) };
  });
  const last = pts[pts.length - 1];
  return { W, H, PAD, path, yTicks, xTicks, lastX: x(last.t.getTime()), lastY: y(last.v) };
});

onMounted(generate);
</script>

<template>
  <section class="view sandbox-view">
    <PageHead
      eyebrow="SIMULATION SANDBOX"
      title="沙盒推演"
      desc="自定义地区、时间段与数值序列，直接跑环境推演与累积胁迫诊断：不落库、不依赖真实设备，适合演练极端天气与试算调控阈值。"
      service="agri-env-forecast"
      icon="cloud"
    >
      <template #meta>
        <span class="meta-chip sb-sim-chip">
          <Icon name="flask" :size="13" />SIMULATED · 结果仅供演示，不代表真实地块预测
        </span>
        <span class="meta-chip"><Icon name="map-pin" :size="13" />{{ signature }}</span>
        <span class="meta-chip"><Icon name="wind" :size="13" />气象边界生成 · 已注入 {{ injectedCount }} 处人工改值</span>
      </template>
      <template #actions>
        <button type="button" class="btn ghost" @click="exportJson">
          <Icon name="download" :size="15" />导出 JSON
        </button>
        <button type="button" class="btn primary" :disabled="running" @click="run">
          <Icon name="play" :size="15" :anim="running ? 'pulse' : ''" :active="running" />
          {{ running ? '运行中…' : '运行推演与诊断' }}
        </button>
      </template>
    </PageHead>

    <div class="sb-grid">
      <section class="panel">
        <div class="panel-head">
          <div>
            <h3>场景设定</h3>
            <p>检索地区 → 由区域气象生成基准曲线 → 表格任意数值可手改；手改的单元格标记为「人为注入」，其余为「气象边界」。</p>
          </div>
          <span class="panel-chip">{{ rows.length }} 点 × 4 指标</span>
        </div>

        <div class="sb-form">
          <label class="field">
            <span>地区（城市 / 区县，也可用气象页回填的经纬度）</span>
            <div class="sb-region-row">
              <input v-model="regionKeyword" type="text" placeholder="如 青岛 / 黄岛 / 潍坊" @keyup.enter="generate" />
              <button type="button" class="btn ghost sm" :disabled="loading" @click="generate">
                <Icon name="refresh" :size="13" :anim="loading ? 'pulse' : ''" :active="loading" />
                {{ loading ? '生成中…' : '按区域气象生成' }}
              </button>
            </div>
          </label>

          <div class="sb-row">
            <span class="sb-label">样本窗口</span>
            <div class="range-chips">
              <button
                v-for="h in [24, 48, 72]"
                :key="h"
                type="button"
                class="range-chip"
                :class="{ on: windowHours === h }"
                @click="windowHours = h; generate()"
              >{{ h }}h</button>
            </div>
          </div>

          <div class="sb-row">
            <span class="sb-label">推演时长</span>
            <div class="range-chips">
              <button
                v-for="h in [6, 12, 24]"
                :key="h"
                type="button"
                class="range-chip"
                :class="{ on: horizon === h }"
                @click="horizon = h"
              >{{ h }}h</button>
            </div>
          </div>

          <div class="sb-pair">
            <label class="field">
              <span>作物</span>
              <input v-model="cropName" type="text" placeholder="如 番茄" />
            </label>
            <label class="field">
              <span>生育期</span>
              <select v-model="growthStage">
                <option v-for="s in STAGE_OPTIONS" :key="s" :value="s">{{ s }}</option>
              </select>
            </label>
          </div>

          <div class="sb-row">
            <span class="sb-label">时段说明</span>
            <div class="metric-chips">
              <span class="metric-chip on" style="cursor: default">气象边界段</span>
              <span class="metric-chip" style="cursor: default">人为注入段（手改单元格）</span>
            </div>
          </div>

          <span class="toolbar-note sb-note-inline">
            <Icon name="info" :size="13" />整点样本由区域气象换算：气温/湿度/光照来自气象源，墒情由降水与蒸散推算；样本只用于本次计算，不写库
          </span>
        </div>

        <div class="sb-table-wrap">
          <table class="sb-table">
            <thead>
              <tr>
                <th>时间</th>
                <th v-for="m in METRICS" :key="m.code">{{ m.name }}<em>{{ m.unit }}</em></th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="(row, i) in rows" :key="i" :class="{ 'sb-injected-row': isEditedRow(row) }">
                <td>{{ row.time.slice(5, 16) }}</td>
                <td v-for="m in METRICS" :key="m.code">
                  <input
                    v-model.number="row[m.code]"
                    type="number"
                    step="0.1"
                    :class="{ 'sb-injected': isEditedCell(row, m.code) }"
                    @input="markEdited(row, m.code)"
                  />
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>

      <div class="sb-result">
        <section class="panel">
          <div class="panel-head">
            <div>
              <h3>推演曲线 · {{ forecast?.horizonHours || horizon }} 小时</h3>
              <p v-if="forecast">
                锚点 {{ forecast.anchor }} · 置信度 {{ forecast.confidenceLevel }} · {{ degradeText }}
              </p>
              <p v-else>尚未运行：先选场景并生成样本，再点击右上角「运行推演与诊断」。</p>
            </div>
            <div class="metric-chips">
              <button
                v-for="m in METRICS"
                :key="m.code"
                type="button"
                class="metric-chip"
                :class="{ on: metric === m.code }"
                @click="metric = m.code"
              >
                <Icon :name="m.icon" :size="13" />{{ m.name }}
              </button>
            </div>
          </div>

          <div v-if="chart" class="sb-chart">
            <svg class="sb-svg" :viewBox="`0 0 ${chart.W} ${chart.H}`" preserveAspectRatio="none">
              <g class="sb-grid">
                <line v-for="(t, i) in chart.yTicks" :key="'y' + i" :x1="chart.PAD.l" :x2="chart.W - chart.PAD.r" :y1="t.y" :y2="t.y" />
                <text v-for="(t, i) in chart.yTicks" :key="'yt' + i" :x="chart.PAD.l - 8" :y="t.y + 3" text-anchor="end">{{ t.label }}</text>
                <text v-for="(t, i) in chart.xTicks" :key="'xt' + i" :x="t.x" :y="chart.H - 8" text-anchor="middle">{{ t.label }}</text>
              </g>
              <path :d="chart.path" class="sb-line" />
              <circle :cx="chart.lastX" :cy="chart.lastY" r="3.2" class="sb-dot" />
              <text :x="chart.W - chart.PAD.r" :y="chart.PAD.t - 8" text-anchor="end" class="sb-sim-text">SIMULATED</text>
            </svg>
          </div>
          <div v-else class="side-empty">
            <Icon name="cloud" :size="24" />
            <p>先选场景并生成样本，再运行推演与诊断。</p>
          </div>
        </section>

        <section class="panel">
          <div class="panel-head">
            <div>
              <h3>诊断结论</h3>
              <p>复用累积胁迫模型：区分瞬时超限与持续累积伤害，无设备快照时根因偏自然天气驱动。</p>
            </div>
            <span v-if="diagnosis" class="level-pill" :class="`lv-${LEVEL_TONE[diagnosis.stressLevel] || 'ok'}`">
              {{ LEVEL_TEXT[diagnosis.stressLevel] || '正常' }}
            </span>
          </div>

          <template v-if="diagnosis">
            <div class="dx-head">
              <div class="dx-title">
                <span class="dx-eyebrow">SIMULATED DIAGNOSIS</span>
                <h3>{{ TYPE_TEXT[diagnosis.dominantType] || '环境平稳' }}</h3>
                <p>{{ diagnosis.summary }}</p>
              </div>
            </div>

            <div class="dx-metrics">
              <div><span>累积时长</span><b>{{ diagnosis.accumulatedMinutes || 0 }} <small>分钟</small></b></div>
              <div><span>累积指数</span><b>{{ fmtValue(diagnosis.accumulateIndex) }}</b></div>
              <div><span>根因</span><b class="as-text">{{ ROOT_TEXT[diagnosis.rootCause] || '待核实' }}</b></div>
              <div>
                <span>数据质量</span>
                <b class="as-text">
                  {{ diagnosis.dataQuality === 'DRIFT_FILTERED' ? '已剔除漂移' : diagnosis.dataQuality === 'NO_DATA' ? '无可用数据' : '正常' }}
                </b>
              </div>
            </div>

            <div v-if="diagnosis.events?.length" class="dx-events">
              <div
                v-for="e in diagnosis.events"
                :key="e.stressType"
                class="dx-event"
                :class="`ev-${LEVEL_TONE[e.stressLevel]}`"
              >
                <div class="ev-top">
                  <b>{{ TYPE_TEXT[e.stressType] || e.stressType }}</b>
                  <span>{{ LEVEL_TEXT[e.stressLevel] }}</span>
                </div>
                <div class="ev-meta">
                  <span>累积 {{ e.accumulatedMinutes }} 分钟</span>
                  <span>峰值 {{ fmtValue(e.peakValue) }} / 阈值 {{ fmtValue(e.thresholdValue) }}</span>
                </div>
              </div>
            </div>
            <div v-else class="empty-inline">窗口内各指标均处于耐受区间，未形成累积胁迫</div>

            <div class="sb-foot">
              <span>有效样本 {{ diagnosis.sampleCount }} 条</span>
              <span>剔除 {{ diagnosis.droppedSamples }} 条</span>
              <span>{{ cropName || '未指定作物' }} · {{ growthStage }}</span>
            </div>
          </template>
          <div v-else class="side-empty">
            <Icon name="shield" :size="24" />
            <p>尚未运行诊断，先选场景并生成样本。</p>
          </div>
        </section>
      </div>
    </div>
  </section>
</template>
