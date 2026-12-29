<script setup>
/**
 * 环境数据 · 三合一工作台
 * ① 天气 App 风格实况指标卡；② 多通道时序画布（历史 + 当前锚点 + 推演预报）；
 * ③ 右侧可收起抽屉：当前胁迫诊断 / 未来推演预报。
 */
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import PageHead from '../components/PageHead.vue';
import Icon from '../components/Icon.vue';
import Sparkline from '../components/Sparkline.vue';
import EnvTimelineCanvas from '../components/EnvTimelineCanvas.vue';
import * as api from '../api';
import { useToast } from '../composables/useToast';
import { ensureAuth, isLoggedIn } from '../composables/useAuth';
import { startTask, updateTask, completeTask, failTask } from '../composables/useTasks';
import { fmtDate, fmtNum } from '../utils/format';

const route = useRoute();
const router = useRouter();
const { toast } = useToast();

const METRICS = [
  { code: 'TEMP', name: '温度', unit: '℃', icon: 'thermometer', tone: 'rose' },
  { code: 'HUMIDITY', name: '湿度', unit: '%', icon: 'drop', tone: 'blue' },
  { code: 'SOIL_MOISTURE', name: '土壤湿度', unit: '%', icon: 'drop', tone: 'green' },
  { code: 'LIGHT', name: '光照', unit: 'lux', icon: 'sun', tone: 'amber' }
];
const CODE_BY_NAME = { 温度: 'TEMP', 湿度: 'HUMIDITY', 土壤湿度: 'SOIL_MOISTURE', 光照: 'LIGHT' };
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
const PLAN_TEXT = { CONSERVATIVE: '保守', ENERGY_SAVING: '节能', CROP_FIRST: '优先保作物' };

const farms = ref([]);
const farmId = ref('');
const hours = ref(48);
const metric = ref('TEMP');
const latest = ref([]);
const timeline = ref(null);
const diagnosis = ref(null);
const retro = ref(null);
const forecast = ref(null);
const forecastLoading = ref(false);
const diagnosing = ref(false);
const loading = ref(true);
const sideTab = ref('diagnosis');
const collapsed = ref(false);
const horizon = ref(24);
const previewPlanId = ref(null);
const refreshedAt = ref('');
const canvasRef = ref(null);
let pollTimer = null;

/* ---------- 区域气象（agri-meteo）：室外边界参考数据 ---------- */
const meteo = ref(null);
const meteoLoading = ref(false);
const meteoError = ref('');
const useBoundary = ref(true);
const boundaryAdjust = ref(null);

const selectedFarm = computed(() => farms.value.find((f) => String(f.id) === String(farmId.value)) || null);
const thresholds = computed(() => timeline.value?.thresholds || {});
const channels = computed(() => timeline.value?.channels || []);
const forecastChannels = computed(() => forecast.value?.channels || []);
const anchor = computed(() => timeline.value?.anchor || '');
const activeDiagnosis = computed(() => retro.value || diagnosis.value);
const riskWindows = computed(() => forecast.value?.prechecks || []);
const plans = computed(() => forecast.value?.plans || []);
const prescriptions = computed(() => activeDiagnosis.value?.prescriptions || []);
const hasRisk = computed(() => riskWindows.value.length > 0 || (activeDiagnosis.value && activeDiagnosis.value.stressLevel !== 'NONE'));

/** 室内指标 → 室外气象字段（仅气温/湿度/光照有同轴可比量） */
const BOUNDARY_FIELD = { TEMP: 'temp', HUMIDITY: 'humidity', LIGHT: 'light' };
const meteoRegion = computed(() => meteo.value?.region || null);
const meteoSignature = computed(() => {
  const r = meteoRegion.value;
  if (!r) return '';
  return r.district ? `${r.city} · ${r.district}` : r.city;
});
const meteoPoints = computed(() => [...(meteo.value?.history || []), ...(meteo.value?.forecast || [])]);
const boundarySeries = computed(() => {
  if (!useBoundary.value) return [];
  const field = BOUNDARY_FIELD[metric.value];
  if (!field) return [];
  return meteoPoints.value
    .map((p) => ({ t: p.time, v: Number(p[field]) }))
    .filter((p) => Number.isFinite(p.v));
});
const boundaryBand = computed(() => {
  if (!useBoundary.value || metric.value !== 'TEMP') return [];
  return (meteo.value?.forecast || [])
    .map((p) => ({ t: p.time, lo: Number(p.lowerBound), hi: Number(p.upperBound) }))
    .filter((p) => Number.isFinite(p.lo) && Number.isFinite(p.hi));
});
/** 降雨时段：把逐小时降水合并成连续色块 */
const rainBlocks = computed(() => {
  const blocks = [];
  let start = null;
  let prev = null;
  (meteoPoints.value || []).forEach((p) => {
    const wet = Number(p.precip) >= 0.1;
    if (wet) {
      if (!start) start = p.time;
      prev = p.time;
    } else if (start) {
      blocks.push({ start, end: prev });
      start = null;
    }
  });
  if (start) blocks.push({ start, end: prev });
  return blocks;
});
const windNodes = computed(() =>
  (meteoPoints.value || [])
    .filter((p) => Number(p.windSpeed) >= 8)
    .map((p) => ({ t: p.time, v: p.windSpeed }))
    .slice(0, 12)
);

/** 室外气象卡片组：数值取自实况，降水/日照取未来 24h 预报 */
const outdoorCards = computed(() => {
  const cur = meteo.value?.current;
  if (!cur) return [];
  const his = meteo.value.history || [];
  const fc = meteo.value.forecast || [];
  const brief = meteo.value.brief || {};
  const series = (key, list) => (list || []).map((p) => Number(p[key]));
  const delta = (list) => {
    if (!list || list.length < 2) return null;
    const d = list[list.length - 1] - list[list.length - 2];
    if (!Number.isFinite(d) || Math.abs(d) < 1e-6) return { dir: 'flat', value: 0 };
    return { dir: d > 0 ? 'up' : 'down', value: d };
  };
  const conf = { key: cur.confidence, label: cur.confidenceLabel };
  // 降水预报与日照时长取自未来序列，可信度按预报档标注
  const fcConf = { key: brief.confidence || cur.confidence, label: brief.confidenceLabel || cur.confidenceLabel };
  const tempSeries = series('temp', his);
  const humSeries = series('humidity', his);
  const windSeries = series('windSpeed', his);
  const cloudSeries = series('cloud', his);
  return [
    {
      key: 'OUT_TEMP', name: '室外气温', icon: 'thermometer', unit: '℃', dec: 1,
      value: cur.temp, delta: delta(tempSeries), spark: tempSeries.slice(-14), conf, metric: 'TEMP'
    },
    {
      key: 'OUT_HUMIDITY', name: '室外相对湿度', icon: 'drop', unit: '%', dec: 1,
      value: cur.humidity, delta: delta(humSeries), spark: humSeries.slice(-14), conf, metric: 'HUMIDITY'
    },
    {
      key: 'OUT_WIND', name: '风速风向', icon: 'wind', unit: 'm/s', dec: 1,
      value: cur.windSpeed, delta: delta(windSeries), spark: windSeries.slice(-14), conf, metric: 'LIGHT',
      extra: `${cur.windDirText || ''} ${cur.windScale || 0} 级`
    },
    {
      key: 'OUT_CLOUD', name: '云量', icon: 'cloud', unit: '%', dec: 0,
      value: cur.cloud, delta: delta(cloudSeries), spark: cloudSeries.slice(-14), conf, metric: 'LIGHT'
    },
    {
      key: 'OUT_PRECIP', name: '降水预报', icon: 'cloud-rain', unit: 'mm', dec: 1,
      value: brief.sumPrecip ?? 0, delta: null, spark: series('precip', fc), conf: fcConf, metric: null,
      extra: `概率 ${Math.round(cur.precipProb || 0)}% · ${brief.rainHours || 0}h 雨段`
    },
    {
      key: 'OUT_SUN', name: '日照时长', icon: 'sun', unit: 'h', dec: 0,
      value: brief.sunshineHours ?? 0, delta: null, spark: (fc || []).map((p) => (p.sunshine ? 1 : 0)), conf: fcConf, metric: null,
      extra: `未来 ${fc.length || 24}h 累计`
    }
  ];
});

/** 概率读取：启用边界因子且有修正结果时用修正值 */
function probOf(w, i) {
  const adj = boundaryAdjust.value;
  if (useBoundary.value && adj && adj.windows && adj.windows[i]) return adj.windows[i].probability;
  return w.probability || 0;
}
function factorOf(w, i) {
  const adj = boundaryAdjust.value;
  if (!adj || !adj.windows || !adj.windows[i]) return null;
  return adj.windows[i];
}

function channelOf(code) {
  return channels.value.find((c) => c.metricCode === code) || null;
}
function latestOf(code) {
  const name = METRICS.find((m) => m.code === code)?.name;
  return latest.value.find((d) => d.metric === name) || null;
}
function seriesOf(code) {
  return (channelOf(code)?.points || []).map((p) => Number(p.v));
}
function deltaOf(code) {
  const pts = seriesOf(code);
  if (pts.length < 2) return null;
  const d = pts[pts.length - 1] - pts[pts.length - 2];
  if (!Number.isFinite(d) || Math.abs(d) < 1e-6) return { dir: 'flat', value: 0 };
  return { dir: d > 0 ? 'up' : 'down', value: d };
}
function statusOf(code, value) {
  const t = thresholds.value;
  const v = Number(value);
  if (!Number.isFinite(v)) return { key: 'idle', label: '无数据' };
  if (code === 'TEMP') {
    if (Number.isFinite(t.HEAT) && v >= t.HEAT) return { key: 'stress', label: '胁迫' };
    if (Number.isFinite(t.HEAT) && v >= t.HEAT - 3) return { key: 'warn', label: '预警' };
  }
  if (code === 'HUMIDITY') {
    if (Number.isFinite(t.HUMID_STUFFY) && v >= t.HUMID_STUFFY) return { key: 'stress', label: '胁迫' };
    if (Number.isFinite(t.HUMID_STUFFY) && v >= t.HUMID_STUFFY - 5) return { key: 'warn', label: '预警' };
  }
  if (code === 'SOIL_MOISTURE') {
    if (Number.isFinite(t.DROUGHT) && v <= t.DROUGHT) return { key: 'stress', label: '胁迫' };
    if (Number.isFinite(t.DROUGHT) && v <= t.DROUGHT + 4) return { key: 'warn', label: '预警' };
  }
  if (code === 'LIGHT') {
    const h = new Date().getHours();
    const day = h >= 6 && h <= 18;
    if (day && Number.isFinite(t.HIGH_LIGHT) && v >= t.HIGH_LIGHT) return { key: 'stress', label: '胁迫' };
    if (day && Number.isFinite(t.LOW_LIGHT) && v <= t.LOW_LIGHT * 1.2) return { key: 'warn', label: '预警' };
  }
  return { key: 'ok', label: '适宜' };
}

const liveCards = computed(() =>
  METRICS.map((m) => {
    const hit = latestOf(m.code);
    const value = hit ? Number(hit.value) : NaN;
    return {
      ...m,
      value,
      deviceNo: hit?.deviceNo || '',
      collectTime: hit?.collectTime || '',
      delta: deltaOf(m.code),
      spark: seriesOf(m.code).slice(-14),
      status: statusOf(m.code, value)
    };
  })
);

function fmtVal(code, v) {
  if (!Number.isFinite(Number(v))) return '—';
  return fmtNum(v, code === 'LIGHT' ? 0 : 1);
}

async function loadFarms() {
  try {
    farms.value = (await api.listFarms()) || [];
    const q = route.query.farmId;
    if (q && farms.value.some((f) => String(f.id) === String(q))) farmId.value = Number(q);
    else if (!farmId.value && farms.value.length) farmId.value = farms.value[0].id;
  } catch (e) {
    toast('地块加载失败：' + e.message, 'error');
  }
}

async function loadLive() {
  if (!farmId.value) return;
  try {
    latest.value = (await api.latestData(farmId.value)) || [];
    refreshedAt.value = fmtDate(new Date().toISOString());
  } catch (e) {
    latest.value = [];
  }
}

async function loadTimeline() {
  if (!farmId.value) return;
  try {
    timeline.value = await api.stressTimeline(farmId.value, hours.value);
    if (timeline.value?.latest) diagnosis.value = timeline.value.latest;
  } catch (e) {
    timeline.value = null;
    toast('时序装载失败：' + e.message, 'error');
  }
}

async function runDiagnose(force = false) {
  if (!farmId.value || diagnosing.value) return;
  if (!ensureAuth('发起胁迫诊断')) return;
  diagnosing.value = true;
  const taskId = startTask({
    title: `胁迫诊断 · ${selectedFarm.value?.name || farmId.value + ' 号地块'}`,
    service: 'agri-stress',
    kind: 'sync',
    route: '/stress',
    steps: ['agri-data · 拉取环境时序', 'agri-stress · 累积胁迫建模', 'agri-alert / agri-user · 结果分发']
  });
  try {
    const res = await api.diagnoseStress({
      parcelId: Number(farmId.value),
      mode: 'REALTIME',
      force
    });
    diagnosis.value = res;
    if (res?.stressLevel && res.stressLevel !== 'NONE') {
      completeTask(taskId, { tone: 'warn', message: `${TYPE_TEXT[res.dominantType] || '环境'}${LEVEL_TEXT[res.stressLevel]}胁迫` });
      toast(`诊断完成：${TYPE_TEXT[res.dominantType] || '环境'}${LEVEL_TEXT[res.stressLevel]}胁迫`, 'warn');
    } else {
      completeTask(taskId, { tone: 'success', message: '窗口内未形成胁迫' });
      toast('诊断完成：窗口内未形成胁迫', 'success');
    }
    await loadTimeline();
  } catch (e) {
    failTask(taskId, e.message);
    toast('诊断失败：' + e.message, 'error');
  } finally {
    diagnosing.value = false;
  }
}

async function runRetro(range) {
  if (!farmId.value) return;
  if (!ensureAuth('回溯胁迫诊断')) return;
  diagnosing.value = true;
  try {
    const res = await api.diagnoseStress({
      parcelId: Number(farmId.value),
      mode: 'RETRO',
      windowStart: range.start,
      windowEnd: range.end,
      force: true
    });
    retro.value = res;
    sideTab.value = 'diagnosis';
    collapsed.value = false;
    toast(`区间复盘完成：${range.start.slice(5, 16)} ~ ${range.end.slice(5, 16)}`, 'success');
  } catch (e) {
    toast('回溯诊断失败：' + e.message, 'error');
  } finally {
    diagnosing.value = false;
  }
}

function onSelectRange(range) {
  if (range.future) {
    sideTab.value = 'forecast';
    collapsed.value = false;
    const hit = riskWindows.value.find((w) => w.start && w.start >= range.start && w.start <= range.end);
    toast(hit ? `该区间命中${TYPE_TEXT[hit.stressType] || '胁迫'}预判窗口` : '该区间推演未命中预胁迫窗口', hit ? 'warn' : 'info');
    return;
  }
  runRetro(range);
}

async function loadForecast() {
  if (!farmId.value) return;
  try {
    forecast.value = await api.getLatestForecast(farmId.value);
  } catch (e) {
    forecast.value = null;
  }
}

/** 地块绑定地区后自动拉取区域气象：先用地块地址做地名解析，再取首屏快照 */
async function loadMeteo() {
  const farm = selectedFarm.value;
  if (!farmId.value) return;
  meteoLoading.value = true;
  meteoError.value = '';
  try {
    const hits = await api.meteoResolve({ q: farm?.address || '青岛市' });
    const spot = (hits || [])[0];
    if (!spot) throw new Error('未匹配到该地块所属气象区域');
    meteo.value = await api.meteoSnapshot({
      regionCode: spot.regionCode,
      district: spot.district,
      lat: spot.lat,
      lon: spot.lon,
      historyHours: hours.value,
      forecastHours: 24,
      days: 7
    });
  } catch (e) {
    meteo.value = null;
    meteoError.value = e.message || '气象源不可用';
  } finally {
    meteoLoading.value = false;
  }
}

/** 用区域气象修正预胁迫概率（只改概率与备注，不改推演曲线） */
async function loadBoundaryAdjust() {
  const r = meteoRegion.value;
  if (!useBoundary.value || !r || !riskWindows.value.length) {
    boundaryAdjust.value = null;
    return;
  }
  try {
    boundaryAdjust.value = await api.meteoAdjustBoundary({
      regionCode: r.regionCode,
      district: r.district,
      lat: r.lat,
      lon: r.lon,
      windows: riskWindows.value.map((w) => ({
        stressType: w.stressType,
        stressLevel: w.stressLevel,
        start: w.start,
        end: w.end,
        probability: w.probability
      }))
    });
  } catch (e) {
    boundaryAdjust.value = null;
  }
}

function outdoorValue(c) {
  if (!Number.isFinite(Number(c.value))) return '—';
  return fmtNum(c.value, c.dec);
}

function stopPolling() {
  if (pollTimer) {
    clearTimeout(pollTimer);
    pollTimer = null;
  }
}

async function createForecast() {
  if (!farmId.value || forecastLoading.value) return;
  if (!ensureAuth('生成环境推演')) return;
  forecastLoading.value = true;
  stopPolling();
  const taskId = startTask({
    title: `环境推演 ${horizon.value}h · ${selectedFarm.value?.name || farmId.value + ' 号地块'}`,
    service: 'agri-env-forecast',
    kind: 'sync',
    route: '/forecast',
    steps: ['agri-env-forecast · 任务排队与并行计算', 'agri-stress · 预胁迫推演', 'agri-device · 生成调控预案']
  });
  try {
    const task = await api.createForecastTask({
      parcelId: Number(farmId.value),
      horizonHours: horizon.value,
      scenario: 'NORMAL'
    });
    updateTask(taskId, { progress: 18 });
    toast('推演任务已排队，正在计算…', 'info');
    let tries = 0;
    const poll = async () => {
      tries += 1;
      try {
        const res = await api.getForecastTask(task.id);
        updateTask(taskId, { progress: Math.min(92, 20 + tries * 6) });
        if (res.status === 'DONE') {
          forecast.value = res;
          forecastLoading.value = false;
          sideTab.value = 'forecast';
          collapsed.value = false;
          completeTask(taskId, { tone: res.prechecks?.length ? 'warn' : 'success', message: res.prechecks?.length ? '识别到预胁迫窗口' : '未来窗口风险可控' });
          toast(res.prechecks?.length ? '推演完成：识别到预胁迫窗口' : '推演完成：未来窗口风险可控', res.prechecks?.length ? 'warn' : 'success');
          return;
        }
        if (res.status === 'FAILED') {
          forecastLoading.value = false;
          failTask(taskId, res.errorMsg || '推演失败');
          toast('推演失败：' + (res.errorMsg || '未知原因'), 'error');
          return;
        }
      } catch (e) {
        /* 继续轮询 */
      }
      if (tries >= 20) {
        forecastLoading.value = false;
        completeTask(taskId, { tone: 'success', message: '任务仍在计算，可稍后在环境推演页查看' });
        toast('推演仍在计算，可稍后在环境推演页查看', 'info');
        return;
      }
      pollTimer = setTimeout(poll, 2500);
    };
    pollTimer = setTimeout(poll, 1500);
  } catch (e) {
    forecastLoading.value = false;
    failTask(taskId, e.message);
    toast('推演任务创建失败：' + e.message, 'error');
  }
}

async function previewPlan(plan) {
  try {
    await api.previewForecastPlan(plan.id);
    previewPlanId.value = previewPlanId.value === plan.id ? null : plan.id;
  } catch (e) {
    toast('预案预览失败：' + e.message, 'error');
  }
}

async function applyPlan(plan) {
  if (!ensureAuth('下发调控预案')) return;
  try {
    const res = await api.applyForecastPlan(plan.id);
    if (res?.success) {
      toast('预案已下发设备执行', 'success');
      await loadForecast();
    } else {
      toast('下发未成功：' + (res?.message || '设备服务不可用'), 'error');
    }
  } catch (e) {
    toast('预案下发失败：' + e.message, 'error');
  }
}

async function dispatchRx(rx) {
  if (!ensureAuth('下发农事处方')) return;
  try {
    const res = await api.dispatchPrescription(rx.id);
    if (res?.success) {
      toast('处方已下发农户任务', 'success');
      if (diagnosis.value) await runDiagnose(false);
    } else {
      toast('下发失败：' + (res?.message || '用户服务不可用'), 'error');
    }
  } catch (e) {
    toast('处方下发失败：' + e.message, 'error');
  }
}

function focusMetric(code) {
  metric.value = code;
  canvasRef.value?.scrollIntoView({ behavior: 'smooth', block: 'center' });
}

/** 点击室外卡片：打开边界图层，有同轴指标时同步切换画布指标 */
function focusOutdoor(c) {
  useBoundary.value = true;
  if (c.metric) {
    metric.value = c.metric;
    canvasRef.value?.scrollIntoView({ behavior: 'smooth', block: 'center' });
  }
}

function clearRetro() {
  retro.value = null;
}

async function refreshAll() {
  loading.value = true;
  try {
    await Promise.all([loadLive(), loadTimeline(), loadForecast(), loadMeteo()]);
    // 游客只读：沿用时间轴内最近一次诊断结论，不自动触发写接口
    if (!diagnosis.value && isLoggedIn.value) await runDiagnose(false);
    await loadBoundaryAdjust();
  } finally {
    loading.value = false;
  }
}

watch(farmId, async (v) => {
  if (!v) return;
  router.replace({ query: { ...route.query, farmId: String(v) } }).catch(() => {});
  retro.value = null;
  diagnosis.value = null;
  forecast.value = null;
  meteo.value = null;
  boundaryAdjust.value = null;
  stopPolling();
  await refreshAll();
});

watch(hours, () => {
  loadTimeline();
  loadMeteo();
});

watch(useBoundary, () => loadBoundaryAdjust());

watch(
  () => riskWindows.value.length,
  () => loadBoundaryAdjust()
);

watch(sideTab, (v) => {
  if (v === 'forecast' && !forecast.value && !forecastLoading.value) loadForecast();
});

onMounted(async () => {
  await loadFarms();
  await refreshAll();
});

onBeforeUnmount(stopPolling);
</script>

<template>
  <section class="view env-view">
    <PageHead
      eyebrow="LIVE · STRESS · FORECAST"
      title="环境数据"
      desc="实况、时序与推演同屏：指标卡对标天气 App，画布串联历史胁迫色带与未来推演，右侧抽屉承载诊断与预案。"
      service="agri-stress"
      icon="data"
    >
      <template #meta>
        <span class="meta-chip"><i class="live-dot"></i>{{ refreshedAt || '—' }}</span>
        <span class="meta-chip"><Icon name="sun" :size="13" />{{ selectedFarm?.cropType || '未定作物' }} · {{ timeline?.growthStage || '生育期待定' }}</span>
        <span class="meta-chip"><Icon name="clock" :size="13" />最新采集 {{ fmtDate(anchor) }}</span>
        <span v-if="meteoSignature" class="meta-chip meteo-chip"><Icon name="wind" :size="13" />{{ meteoSignature }} · 区域气象</span>
      </template>
      <template #actions>
        <label class="switch-chip" :class="{ on: useBoundary }" title="用区域气象修正预胁迫概率，并在时序画布叠加室外边界图层">
          <input v-model="useBoundary" type="checkbox" />
          <span class="switch-track"><i></i></span>
          启用区域气象作为推演边界因子
        </label>
        <button type="button" class="btn ghost" :disabled="forecastLoading" @click="createForecast">
          <Icon name="cloud" :size="15" :anim="forecastLoading ? 'pulse' : ''" :active="forecastLoading" />
          {{ forecastLoading ? '推演计算中…' : '生成推演' }}
        </button>
        <button type="button" class="btn primary" :disabled="diagnosing" @click="runDiagnose(true)">
          <Icon name="shield" :size="15" :anim="diagnosing ? 'pulse' : ''" :active="diagnosing" />
          {{ diagnosing ? '诊断中…' : '立即诊断' }}
        </button>
      </template>
    </PageHead>

    <div class="env-toolbar panel">
      <label class="inline-select">
        <span><Icon name="map-pin" :size="14" /> 监测地块</span>
        <select v-model="farmId">
          <option v-for="f in farms" :key="f.id" :value="f.id">{{ f.name }}</option>
        </select>
      </label>
      <div class="range-chips">
        <button
          v-for="h in [24, 48, 72]"
          :key="h"
          type="button"
          class="range-chip"
          :class="{ on: hours === h }"
          @click="hours = h"
        >{{ h }}h</button>
      </div>
      <span class="toolbar-note">
        <Icon name="info" :size="13" />
        点击指标卡聚焦曲线；在画布上拖动框选时间区间可直接回溯复盘
      </span>
      <span v-if="!isLoggedIn" class="guest-chip"><Icon name="eye" :size="12" />游客只读 · 登录后可诊断与下发</span>
    </div>

    <div class="block-head">
      <span class="block-title"><Icon name="cpu" :size="13" />室内传感 · 真值数据</span>
      <span class="block-sub">采集自本地设备，是胁迫诊断与环境推演的唯一真值输入</span>
    </div>

    <div class="live-grid">
      <button
        v-for="(c, i) in liveCards"
        :key="c.code"
        type="button"
        class="live-card"
        :class="[`tone-${c.tone}`, { active: metric === c.code, stress: c.status.key === 'stress', warn: c.status.key === 'warn' }]"
        v-spring-reveal="{ delay: i * 45, y: 14 }"
        v-spring-hover="{ y: -3, scale: 1.012 }"
        @click="focusMetric(c.code)"
      >
        <div class="lc-head">
          <span class="lc-name">
            <Icon :name="c.icon" :size="15" :anim="hasRisk && c.status.key !== 'ok' ? 'pulse' : ''" :active="hasRisk && c.status.key !== 'ok'" />
            {{ c.name }}
          </span>
          <span class="lc-status" :class="`st-${c.status.key}`">{{ c.status.label }}</span>
        </div>
        <div class="lc-value">
          {{ fmtVal(c.code, c.value) }}<small>{{ c.unit }}</small>
          <em v-if="c.delta" class="lc-delta" :class="c.delta.dir">
            <span class="delta-arrow">{{ c.delta.dir === 'up' ? '↑' : c.delta.dir === 'down' ? '↓' : '·' }}</span>
            {{ fmtNum(Math.abs(c.delta.value), 1) }}
          </em>
        </div>
        <Sparkline :points="c.spark" :color="c.status.key === 'stress' ? 'var(--danger)' : 'var(--brand)'" :height="24" />
        <div class="lc-foot">
          <span>{{ c.deviceNo || '—' }}</span>
          <span>{{ fmtDate(c.collectTime, 'time') }}</span>
        </div>
      </button>
    </div>

    <section class="meteo-block">
      <div class="block-head">
        <span class="block-title"><Icon name="wind" :size="13" />室外区域气象 · 边界参考</span>
        <span class="block-sub">
          {{ meteoSignature || '未绑定地区' }} · {{ meteo?.current?.source || '—' }} · 仅作推演边界，不替代室内真值
        </span>
        <button v-if="meteoError" type="button" class="link-btn" @click="loadMeteo">
          <Icon name="refresh" :size="12" />重试拉取
        </button>
      </div>

      <div v-if="meteoError" class="meteo-degrade">
        <Icon name="warning" :size="13" />
        气象源不可用（{{ meteoError }}）：已退出边界图层与概率修正，仅保留本地传感时序外推
      </div>
      <div v-else-if="meteoLoading && !outdoorCards.length" class="meteo-degrade loading">
        <span class="spinner"></span> 正在拉取区域气象实况与预报…
      </div>
      <div v-else class="live-grid outdoor-grid">
        <button
          v-for="(c, i) in outdoorCards"
          :key="c.key"
          type="button"
          class="live-card outdoor-card"
          :class="{ active: c.metric && metric === c.metric && useBoundary }"
          v-spring-reveal="{ delay: 60 + i * 40, y: 12 }"
          v-spring-hover="{ y: -2, scale: 1.008 }"
          @click="focusOutdoor(c)"
        >
          <div class="lc-head">
            <span class="lc-name"><Icon :name="c.icon" :size="15" />{{ c.name }}</span>
            <span class="conf-tag" :class="`conf-${String(c.conf.key).toLowerCase()}`">{{ c.conf.label }}</span>
          </div>
          <div class="lc-value">
            {{ outdoorValue(c) }}<small>{{ c.unit }}</small>
            <em v-if="c.delta" class="lc-delta" :class="c.delta.dir">
              <span class="delta-arrow">{{ c.delta.dir === 'up' ? '↑' : c.delta.dir === 'down' ? '↓' : '·' }}</span>
              {{ fmtNum(Math.abs(c.delta.value), 1) }}
            </em>
          </div>
          <Sparkline :points="c.spark" color="var(--muted)" :height="22" />
          <div class="lc-foot">
            <span>{{ c.extra || '区域实况反演' }}</span>
            <span>{{ fmtDate(meteo?.current?.time, 'time') }}</span>
          </div>
        </button>
      </div>
    </section>

    <div class="env-main" :class="{ 'side-collapsed': collapsed }">
      <section ref="canvasRef" class="panel canvas-panel">
        <div class="panel-head">
          <div>
            <h3>环境时序 · 历史 + 当前 + 推演</h3>
            <p>实线为已发生历史，竖虚线为最新采集锚点，虚线曲线与半透明带为推演预报及置信区间。</p>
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

        <EnvTimelineCanvas
          :channels="channels"
          :forecast-channels="forecastChannels"
          :metric="metric"
          :anchor="anchor"
          :bands="timeline?.bands || []"
          :thresholds="thresholds"
          :loading="loading"
          :height="330"
          :boundary="boundarySeries"
          :boundary-band="boundaryBand"
          :rain-blocks="rainBlocks"
          :wind-nodes="windNodes"
          :show-boundary="useBoundary"
          boundary-label="室外区域气象"
          indoor-label="室内传感真值"
          @select="onSelectRange"
        />

        <div class="canvas-foot">
          <div class="cf-item"><span>生效高温阈值</span><b>{{ fmtVal('TEMP', thresholds.HEAT) }} ℃</b></div>
          <div class="cf-item"><span>干旱阈值</span><b>{{ fmtVal('SOIL_MOISTURE', thresholds.DROUGHT) }} %</b></div>
          <div class="cf-item"><span>高湿闷棚阈值</span><b>{{ fmtVal('HUMIDITY', thresholds.HUMID_STUFFY) }} %</b></div>
          <div class="cf-item"><span>推演置信度</span><b>{{ forecast?.confidenceLevel || '未推演' }}</b></div>
          <div class="cf-item">
            <span>边界输入</span>
            <b>{{ useBoundary && meteoRegion ? `${meteoSignature} 气象` : '纯本地时序' }}</b>
          </div>
        </div>
      </section>

      <aside class="panel env-side" :class="{ collapsed }">
        <button type="button" class="side-toggle" :aria-label="collapsed ? '展开面板' : '收起面板'" @click="collapsed = !collapsed">
          <Icon :name="collapsed ? 'chevron-left' : 'chevron-right'" :size="15" />
        </button>

        <template v-if="!collapsed">
          <div class="side-tabs">
            <button type="button" :class="{ on: sideTab === 'diagnosis' }" @click="sideTab = 'diagnosis'">
              <Icon name="shield" :size="14" /> 当前胁迫诊断
              <em v-if="activeDiagnosis" :class="`dot-${LEVEL_TONE[activeDiagnosis.stressLevel]}`"></em>
            </button>
            <button type="button" :class="{ on: sideTab === 'forecast' }" @click="sideTab = 'forecast'">
              <Icon name="cloud" :size="14" /> 未来推演预报
              <em v-if="riskWindows.length" class="dot-warn"></em>
            </button>
          </div>

          <div class="side-body">
            <template v-if="sideTab === 'diagnosis'">
              <div v-if="retro" class="retro-banner">
                <span><Icon name="history" :size="13" /> 回溯复盘 · {{ fmtDate(retro.windowStart, 'time') }} ~ {{ fmtDate(retro.windowEnd, 'time') }}</span>
                <button type="button" class="link-btn" @click="clearRetro">返回实时</button>
              </div>

              <template v-if="activeDiagnosis">
                <div class="dx-head">
                  <div class="dx-title">
                    <span class="dx-eyebrow">{{ activeDiagnosis.mode === 'RETRO' ? 'RETRO DIAGNOSIS' : 'REALTIME DIAGNOSIS' }}</span>
                    <h3>{{ TYPE_TEXT[activeDiagnosis.dominantType] || '环境平稳' }}</h3>
                    <p>{{ activeDiagnosis.summary }}</p>
                  </div>
                  <span class="level-pill" :class="`lv-${LEVEL_TONE[activeDiagnosis.stressLevel]}`">
                    {{ LEVEL_TEXT[activeDiagnosis.stressLevel] }}
                  </span>
                </div>

                <div class="dx-metrics">
                  <div><span>累积时长</span><b>{{ activeDiagnosis.accumulatedMinutes || 0 }} <small>分钟</small></b></div>
                  <div><span>累积指数</span><b>{{ fmtNum(activeDiagnosis.accumulateIndex, 1) }}</b></div>
                  <div><span>根因</span><b class="as-text">{{ ROOT_TEXT[activeDiagnosis.rootCause] || '待核实' }}</b></div>
                  <div><span>数据质量</span><b class="as-text">{{ activeDiagnosis.dataQuality === 'DRIFT_FILTERED' ? '已剔除漂移' : '正常' }}</b></div>
                </div>

                <div v-if="activeDiagnosis.events?.length" class="dx-events">
                  <div v-for="e in activeDiagnosis.events" :key="e.stressType" class="dx-event" :class="`ev-${LEVEL_TONE[e.stressLevel]}`">
                    <div class="ev-top">
                      <b>{{ TYPE_TEXT[e.stressType] || e.stressType }}</b>
                      <span>{{ LEVEL_TEXT[e.stressLevel] }}</span>
                    </div>
                    <div class="ev-meta">
                      <span>累积 {{ e.accumulatedMinutes }} 分钟</span>
                      <span>峰值 {{ fmtNum(e.peakValue, 1) }} / 阈值 {{ fmtNum(e.thresholdValue, 1) }}</span>
                    </div>
                  </div>
                </div>

                <div class="rx-block">
                  <div class="rx-head">
                    <span>分级农事处方</span>
                    <em>{{ prescriptions.length }} 项</em>
                  </div>
                  <div v-if="!prescriptions.length" class="empty-inline">当前胁迫等级较低，暂无必须执行的处方</div>
                  <article v-for="rx in prescriptions" :key="rx.id" class="rx-card">
                    <div class="rx-top">
                      <b>{{ rx.title }}</b>
                      <span class="rx-urgency" :class="rx.urgency.toLowerCase()">{{ rx.urgency === 'IMMEDIATE' ? '立即' : rx.urgency === 'TODAY' ? '今日' : '常规' }}</span>
                    </div>
                    <ul class="rx-actions">
                      <li v-for="(a, i) in rx.actions" :key="i">{{ a }}</li>
                    </ul>
                    <div class="rx-foot">
                      <span class="rx-status" :class="rx.status.toLowerCase()">{{ rx.status === 'DISPATCHED' ? '已下发农户' : '待下发' }}</span>
                      <button type="button" class="btn ghost sm" :disabled="rx.status === 'DISPATCHED'" @click="dispatchRx(rx)">
                        <Icon name="user" :size="13" /> 下发给农户
                      </button>
                    </div>
                  </article>
                </div>
              </template>
              <div v-else class="side-empty">
                <Icon name="shield" :size="24" />
                <p>尚未取得诊断结论，点击右上角「立即诊断」基于最新时序计算。</p>
              </div>
            </template>

            <template v-else>
              <div class="fc-head">
                <div class="fc-title">
                  <span class="dx-eyebrow">FORECAST · {{ forecast?.horizonHours || horizon }}H</span>
                  <h3>{{ forecast ? (riskWindows.length ? '存在预胁迫窗口' : '未来窗口风险可控') : '尚未生成推演' }}</h3>
                  <p v-if="forecast">
                    置信度 {{ forecast.confidenceLevel }} · {{ forecast.degradeMode ? '气象源中断，已降级为本地趋势外推' : '含外部气象修正' }}
                  </p>
                  <p v-else>选择推演时长后生成未来环境曲线，系统会自动送入 agri-stress 做预胁迫推演。</p>
                </div>
              </div>

              <div class="fc-controls">
                <div class="range-chips">
                  <button v-for="h in [6, 12, 24]" :key="h" type="button" class="range-chip" :class="{ on: horizon === h }" @click="horizon = h">
                    {{ h }}h
                  </button>
                </div>
                <button type="button" class="btn primary sm" :disabled="forecastLoading" @click="createForecast">
                  <Icon name="play" :size="13" /> {{ forecastLoading ? '计算中…' : '生成推演' }}
                </button>
              </div>

              <div v-if="riskWindows.length" class="fc-windows">
                <div class="rx-head"><span>预胁迫窗口</span><em>{{ riskWindows.length }} 个</em></div>
                <div v-for="(w, i) in riskWindows" :key="i" class="fc-window" :class="`ev-${LEVEL_TONE[w.stressLevel]}`">
                  <b>{{ TYPE_TEXT[w.stressType] || w.stressType }}</b>
                  <span>{{ fmtDate(w.start, 'time') }} ~ {{ fmtDate(w.end, 'time') }}</span>
                  <em>{{ LEVEL_TEXT[w.stressLevel] }} · 概率 {{ Math.round(probOf(w, i) * 100) }}%</em>
                  <div v-if="factorOf(w, i)" class="fc-window-note">
                    概率已结合区域气象修正（{{ factorOf(w, i).adjustFactor }}×）· {{ factorOf(w, i).reason }}
                  </div>
                </div>
              </div>

              <div v-if="plans.length" class="fc-plans">
                <div class="rx-head"><span>调控预案</span><em>三套可切换</em></div>
                <article v-for="p in plans" :key="p.id" class="plan-card" :class="{ applied: p.status === 'APPLIED' }">
                  <div class="plan-top">
                    <b>{{ p.planTypeLabel || PLAN_TEXT[p.planType] }}</b>
                    <span class="plan-risk" :class="`lv-${LEVEL_TONE[p.riskLevel] || 'ok'}`">{{ LEVEL_TEXT[p.riskLevel] || '低' }}</span>
                  </div>
                  <p class="plan-title">{{ p.title }}</p>
                  <div class="plan-actions">
                    <span v-for="(a, i) in p.actions" :key="i">{{ a.deviceType }} · {{ a.window }}</span>
                  </div>
                  <p class="plan-effect">{{ p.expectedEffect }}</p>
                  <div v-if="previewPlanId === p.id" class="plan-preview">
                    <span v-for="(a, i) in p.actions" :key="'pv' + i">{{ a.deviceType }} {{ a.action }} · {{ a.window }} · {{ a.note }}</span>
                  </div>
                  <div class="plan-foot">
                    <button type="button" class="btn ghost sm" @click="previewPlan(p)">{{ previewPlanId === p.id ? '收起' : '预览' }}</button>
                    <button type="button" class="btn primary sm" :disabled="p.status === 'APPLIED'" @click="applyPlan(p)">
                      {{ p.status === 'APPLIED' ? '已下发' : '确认下发' }}
                    </button>
                  </div>
                </article>
              </div>

              <div v-if="!forecast" class="side-empty">
                <Icon name="cloud" :size="24" />
                <p>暂无推演结果，点击「生成推演」计算未来 6/12/24 小时环境曲线。</p>
              </div>
            </template>
          </div>
        </template>
      </aside>
    </div>
  </section>
</template>
