<script setup>
/**
 * 区域气象 & 大田胁迫预演（模块归属 agri-meteo 气象中台）
 * 左侧：区域气象实况 / 7 日逐日 / 历史时序 + 未来 24h 置信区间；
 * 右侧：仅由区域气象驱动的大田胁迫模拟（复用 agri-stress 累积胁迫模型），输出分级农事处方；
 * 底部：把该地区气象边界参数同步至 agri-env-forecast，生成三套调控预案。
 * 本页面为露天大田模式，无本地传感器，结果仅作参考。
 */
import { computed, onBeforeUnmount, onMounted, ref } from 'vue';
import { useRouter } from 'vue-router';
import PageHead from '../components/PageHead.vue';
import Icon from '../components/Icon.vue';
import EnvTimelineCanvas from '../components/EnvTimelineCanvas.vue';
import * as api from '../api';
import { useToast } from '../composables/useToast';
import { isLoggedIn, openAuth } from '../composables/useAuth';
import { fmtDate, fmtNum } from '../utils/format';

const { toast } = useToast();
const router = useRouter();

const CROPS = ['番茄', '黄瓜', '生菜', '小麦', '玉米', '苹果'];
const STAGES = ['苗期', '开花期', '结果期'];
const LEVEL_TEXT = { NONE: '正常', LOW: '轻度', MEDIUM: '中度', HIGH: '重度' };
const LEVEL_TONE = { NONE: 'ok', LOW: 'watch', MEDIUM: 'warn', HIGH: 'danger' };
const RISK_TYPES = [
  { code: 'DROUGHT', name: '干旱', icon: 'drop' },
  { code: 'HEAT', name: '高温', icon: 'thermometer' },
  { code: 'HIGH_LIGHT', name: '强光', icon: 'sun' },
  { code: 'LOW_LIGHT', name: '弱光', icon: 'cloud' },
  { code: 'HUMID_STUFFY', name: '高湿闷棚', icon: 'wind' }
];
const LIVE = [
  { key: 'temp', name: '气温', unit: '℃', icon: 'thermometer', dec: 1 },
  { key: 'humidity', name: '湿度', unit: '%', icon: 'drop', dec: 1 },
  { key: 'windSpeed', name: '风速', unit: 'm/s', icon: 'wind', dec: 1 },
  { key: 'precip', name: '降水', unit: 'mm', icon: 'cloud-rain', dec: 1 },
  { key: 'cloud', name: '云量', unit: '%', icon: 'cloud', dec: 0 },
  { key: 'uv', name: '紫外线', unit: '', icon: 'sun-uv', dec: 1 },
  { key: 'dew', name: '露点', unit: '℃', icon: 'thermometer', dec: 1 }
];
const METRICS = [
  { code: 'TEMP', name: '气温', field: 'temp', icon: 'thermometer' },
  { code: 'HUMIDITY', name: '湿度', field: 'humidity', icon: 'drop' },
  { code: 'SOIL_MOISTURE', name: '土壤墒情', field: 'soilMoisture', icon: 'drop' },
  { code: 'LIGHT', name: '光照', field: 'light', icon: 'sun' }
];
/** 分级大田农事处方模板（按胁迫类型 × 等级） */
const RX_LIB = {
  DROUGHT: {
    HIGH: ['立即滴灌 20–25mm，分两次间隔 6h 完成', '行间覆盖秸秆保墒，暂停中耕作业', '24h 后复测墒情，未回升至 45% 以上则补灌'],
    MEDIUM: ['启动滴灌 12–15mm，避开正午时段', '叶面喷施抗旱剂，减少蒸腾'],
    LOW: ['关注墒情日变化，必要时轻灌 8mm']
  },
  HEAT: {
    HIGH: ['11:00–16:00 启用微喷降温 2 次，每次 8 分钟', '干旱区段补灌以提升热容，降低近地温度', '巡查叶片萎蔫，必要时喷施磷酸二氢钾'],
    MEDIUM: ['午间小水勤灌，降低根际温度', '避免正午追肥'],
    LOW: ['记录高温时段，关注后续升温']
  },
  HIGH_LIGHT: {
    HIGH: ['10:00–15:00 覆盖遮阳网，遮光率 40%', '配合小水勤灌，避免强光叠加高温灼伤'],
    MEDIUM: ['酌情遮阳，优先保护幼嫩部位'],
    LOW: ['光照偏强但未达胁迫，保持观测']
  },
  LOW_LIGHT: {
    HIGH: ['如为设施区段可补光 4h，大田区段以叶面补碳为主', '适当疏除过密枝叶改善透光', '暂缓灌溉以防徒长'],
    MEDIUM: ['喷施氨基酸叶面肥，缓解弱光徒长'],
    LOW: ['连阴天结束后再安排灌溉与施肥']
  },
  HUMID_STUFFY: {
    HIGH: ['雨停后及时清沟排渍，降低田间持水', '高湿时段避免整枝打杈，减少伤口', '喷施保护性杀菌剂预防病害'],
    MEDIUM: ['雨隙间通风降湿，加快叶面干燥'],
    LOW: ['关注雨后病害发生趋势']
  }
};

const keyword = ref('山东 青岛 黄岛');
const latInput = ref('');
const lonInput = ref('');
const crop = ref('番茄');
const stage = ref('结果期');
const spots = ref([]);
const spot = ref(null);
const snapshot = ref(null);
const field = ref(null);
const diagnosis = ref(null);
const boundary = ref(null);
const loading = ref(false);
const metric = ref('TEMP');
const showForecastLayer = ref(true);
const drawer = ref(null);
const needLogin = ref(false);
const nowText = ref(fmtDate(new Date().toISOString()));
let ticker = null;

const spotLabel = computed(() => {
  const s = spot.value;
  if (!s) return '未选择地区';
  return s.district ? `${s.city} · ${s.district}` : s.city;
});
const current = computed(() => snapshot.value?.current || null);
const brief = computed(() => snapshot.value?.brief || null);
const daily = computed(() => snapshot.value?.daily || []);
const regionInfo = computed(() => spot.value || snapshot.value?.region || null);

/** 实况卡片组：数据全部来自区域气象（无本地传感器） */
const liveCards = computed(() => {
  const cur = current.value;
  const his = snapshot.value?.history || [];
  if (!cur) return [];
  return LIVE.map((m) => {
    const series = his.map((p) => Number(p[m.key])).slice(-16);
    let extra = cur.confidenceLabel;
    if (m.key === 'windSpeed') extra = `${cur.windDirText || ''} ${cur.windScale || 0} 级`;
    if (m.key === 'precip') extra = cur.precip >= 0.1 ? '当前有降水' : '当前无降水';
    if (m.key === 'uv') extra = cur.uv >= 3 ? '紫外线偏强' : '紫外线较弱';
    return { ...m, value: cur[m.key], series, conf: cur.confidenceLabel, confKey: cur.confidence, extra };
  });
});

const metricField = computed(() => METRICS.find((m) => m.code === metric.value)?.field || 'temp');

/** 历史时序通道（由区域气象换算的四类样本宽表提供） */
const chartChannels = computed(() => {
  const rows = field.value?.rows || [];
  return [
    {
      metricCode: metric.value,
      points: rows.map((r) => ({ t: r.time, v: r[metricField.value] }))
    }
  ];
});

/** 未来 24h 预报：气温带上下界，其余指标仅虚线外推 */
const chartForecast = computed(() => {
  if (!showForecastLayer.value) return [];
  const fc = snapshot.value?.forecast || [];
  if (!fc.length) return [];
  const m = METRICS.find((x) => x.code === metric.value);
  return [
    {
      metricCode: metric.value,
      points: fc.map((p) => ({
        time: p.time,
        value: p[m.field],
        lowerBound: metric.value === 'TEMP' ? p.lowerBound : null,
        upperBound: metric.value === 'TEMP' ? p.upperBound : null
      }))
    }
  ];
});

/** 风险概率基准：由累积时长与等级换算，随后叠加区域气象修正 */
function baseProb(e) {
  const minutes = e?.accumulatedMinutes || 0;
  const cap = e.stressLevel === 'HIGH' ? 180 : e.stressLevel === 'MEDIUM' ? 240 : 300;
  return Math.min(0.95, Math.max(0.08, 0.12 + (minutes / cap) * 0.78));
}

const riskRows = computed(() => {
  const dx = diagnosis.value;
  if (!dx) return [];
  const events = dx.events || [];
  const adj = boundary.value?.windows || [];
  return RISK_TYPES.map((t) => {
    const e = events.find((x) => x.stressType === t.code);
    const a = adj.find((x) => x.stressType === t.code);
    const base = e ? baseProb(e) : 0.06;
    return {
      ...t,
      level: e?.stressLevel || 'NONE',
      minutes: e?.accumulatedMinutes || 0,
      accumulateIndex: e?.exceedRatio != null ? Number(e.exceedRatio) : (e?.accumulatedMinutes || 0) / 60,
      peak: e?.peakValue,
      threshold: e?.thresholdValue,
      baseProbability: base,
      probability: a ? a.probability : base,
      factor: a?.adjustFactor || 1,
      reason: a?.reason || '',
      window: e?.startedAt
        ? `${fmtDate(e.startedAt)} ~ ${fmtDate(e.endedAt || e.startedAt)}`
        : '窗口内未触发'
    };
  }).sort((a, b) => b.probability - a.probability);
});

const dominant = computed(() => riskRows.value[0] || null);
const prescriptions = computed(() => {
  const top = dominant.value;
  if (!top || top.level === 'NONE') return [];
  const lib = RX_LIB[top.code] || {};
  return lib[top.level] || lib.LOW || [];
});
const planNotes = computed(() => boundary.value?.planNotes || []);

function plotValue(v, dec) {
  const n = Number(v);
  if (!Number.isFinite(n)) return '—';
  return fmtNum(n, dec);
}

async function resolveSpot(params) {
  const hits = await api.meteoResolve(params);
  spots.value = hits || [];
  if (!spots.value.length) throw new Error('未匹配到该地区');
  pickSpot(spots.value[0]);
}

function pickSpot(s) {
  spot.value = s;
  latInput.value = Number(s.lat).toFixed(2);
  lonInput.value = Number(s.lon).toFixed(2);
}

async function search() {
  if (loading.value) return;
  loading.value = true;
  try {
    await resolveSpot({ q: keyword.value });
    await loadAll();
    toast(`已切换至 ${spotLabel.value} 区域气象`, 'success');
  } catch (e) {
    toast('检索失败：' + e.message, 'error');
  } finally {
    loading.value = false;
  }
}

async function locateByCoords() {
  const lat = Number(latInput.value);
  const lon = Number(lonInput.value);
  if (!Number.isFinite(lat) || !Number.isFinite(lon)) {
    toast('请先填写有效的经纬度', 'warn');
    return;
  }
  loading.value = true;
  try {
    await resolveSpot({ lat, lon });
    keyword.value = spotLabel.value;
    await loadAll();
    toast(`已按经纬度回填 ${spotLabel.value}`, 'success');
  } catch (e) {
    toast('定位失败：' + e.message, 'error');
  } finally {
    loading.value = false;
  }
}

/** 核心链路：区域气象 → 四类指标样本 → 累积胁迫模型 → 边界修正 */
async function loadAll() {
  const s = spot.value;
  if (!s) return;
  loading.value = true;
  try {
    const base = { regionCode: s.regionCode, district: s.district, lat: s.lat, lon: s.lon };
    const [snap, fs] = await Promise.all([
      api.meteoSnapshot({ ...base, historyHours: 48, forecastHours: 24, days: 7 }),
      api.meteoFieldSeries({ ...base, hours: 48 })
    ]);
    snapshot.value = snap;
    field.value = fs;
    // 胁迫诊断走 agri-stress 写接口：游客只看气象，登录后才跑模型
    if (!isLoggedIn.value) {
      needLogin.value = true;
      diagnosis.value = null;
      boundary.value = null;
      return;
    }
    needLogin.value = false;
    diagnosis.value = await api.adhocDiagnose({
      greenhouse: false,
      cropName: crop.value,
      growthStage: stage.value,
      samples: fs.samples
    });
    const events = diagnosis.value?.events || [];
    if (events.length) {
      boundary.value = await api.meteoAdjustBoundary({
        ...base,
        cropName: crop.value,
        growthStage: stage.value,
        windows: events.map((e) => ({
          stressType: e.stressType,
          stressLevel: e.stressLevel,
          start: e.startedAt,
          end: e.endedAt || e.startedAt,
          probability: baseProb(e)
        }))
      });
    } else {
      boundary.value = null;
    }
  } catch (e) {
    toast('区域气象或胁迫模拟失败：' + e.message, 'error');
  } finally {
    loading.value = false;
  }
}

/** 迷你趋势线坐标串（viewBox 0 0 100 22） */
function sparkPoints(series) {
  const nums = (series || []).map(Number).filter((n) => Number.isFinite(n));
  if (nums.length < 2) return '';
  const min = Math.min(...nums);
  const max = Math.max(...nums);
  const span = max - min || 1;
  return nums
    .map((v, i) => {
      const x = (i / (nums.length - 1)) * 100;
      const y = 19 - ((v - min) / span) * 16;
      return `${x.toFixed(1)},${y.toFixed(1)}`;
    })
    .join(' ');
}

function openRisk(row) {
  drawer.value = row;
}

function syncToForecast() {
  const s = regionInfo.value;
  const query = {
    meteoRegion: s?.regionCode || '',
    meteoDistrict: s?.district || '',
    lat: s?.lat || '',
    lon: s?.lon || '',
    crop: crop.value,
    stage: stage.value,
    autostart: '1'
  };
  router.push({ path: '/forecast', query });
  toast('已携带区域气象边界参数跳转环境推演，将生成三套预案', 'success');
}

/* ---------- 抽屉手势退场 ---------- */
let dragStart = null;
function drawerDown(e) {
  dragStart = { y: e.clientY };
  try {
    e.currentTarget.setPointerCapture(e.pointerId);
  } catch (err) {
    /* ignore */
  }
}
function drawerMove(e) {
  if (!dragStart) return;
  if (e.clientY - dragStart.y > 70) {
    drawer.value = null;
    dragStart = null;
  }
}
function drawerUp() {
  dragStart = null;
}

onMounted(async () => {
  ticker = setInterval(() => {
    nowText.value = fmtDate(new Date().toISOString());
  }, 60000);
  try {
    await resolveSpot({ q: keyword.value });
    await loadAll();
  } catch (e) {
    toast('初始气象加载失败：' + e.message, 'error');
  }
});
onBeforeUnmount(() => {
  if (ticker) clearInterval(ticker);
});
</script>

<template>
  <section class="view meteo-view">
    <PageHead
      eyebrow="REGIONAL METEO · FIELD STRESS"
      title="区域气象 & 大田胁迫预演"
      desc="按城市/区县或经纬度锁定地区，以区域气象作为唯一边界输入驱动大田胁迫模型；顶部地区检索、左侧气象实况与时序、右侧大田胁迫模拟与农事处方，底部一键同步至环境推演。"
      service="agri-meteo"
      icon="cloud"
    >
      <template #meta>
        <span class="meta-chip"><i class="live-dot"></i>{{ nowText }}</span>
        <span class="meta-chip"><Icon name="map-pin" :size="13" />{{ spotLabel }}</span>
        <span v-if="regionInfo" class="meta-chip"><Icon name="compass" :size="13" />{{ regionInfo.zoneLabel || regionInfo.zone }} · 海拔 {{ regionInfo.elevation }}m</span>
        <span class="meta-chip meteo-chip"><Icon name="info" :size="13" />露天大田模拟 · 无本地传感器 · 结果仅作参考</span>
      </template>
      <template #actions>
        <button type="button" class="btn primary" :disabled="loading" @click="search">
          <Icon name="search" :size="15" :anim="loading ? 'pulse' : ''" :active="loading" />
          {{ loading ? '检索与模拟中…' : '检索并模拟' }}
        </button>
      </template>
    </PageHead>

    <section class="panel mx-search">
      <label class="mx-field">
        <span>地区检索</span>
        <div class="mx-input">
          <Icon name="search" :size="14" />
          <input v-model="keyword" type="text" placeholder="城市 / 区县，如 青岛、黄岛、潍坊" @keyup.enter="search" />
        </div>
      </label>
      <label class="mx-field narrow">
        <span>纬度</span>
        <input v-model="latInput" type="text" placeholder="35.96" />
      </label>
      <label class="mx-field narrow">
        <span>经度</span>
        <input v-model="lonInput" type="text" placeholder="120.20" />
      </label>
      <button type="button" class="btn ghost sm" @click="locateByCoords">
        <Icon name="target" :size="13" />按经纬度定位
      </button>
      <label class="mx-field">
        <span>作物品种</span>
        <select v-model="crop">
          <option v-for="c in CROPS" :key="c" :value="c">{{ c }}</option>
        </select>
      </label>
      <label class="mx-field">
        <span>生育期</span>
        <select v-model="stage">
          <option v-for="s in STAGES" :key="s" :value="s">{{ s }}</option>
        </select>
      </label>
      <button type="button" class="btn primary sm" :disabled="loading" @click="search">
        <Icon name="play" :size="13" />{{ loading ? '模拟中…' : '检索' }}
      </button>
      <div v-if="spots.length > 1" class="mx-spots">
        <span class="mx-spots-label">匹配到 {{ spots.length }} 个地区：</span>
        <button
          v-for="s in spots"
          :key="s.regionCode + (s.district || '')"
          type="button"
          class="mx-spot"
          :class="{ on: spot && s.lat === spot.lat && s.lon === spot.lon }"
          @click="pickSpot(s); loadAll()"
        >
          {{ s.city }}{{ s.district ? ' · ' + s.district : '' }}
        </button>
      </div>
    </section>

    <div class="mx-grid">
      <div class="mx-col-left">
        <section class="panel mx-live-panel">
          <div class="panel-head">
            <div>
              <h3>区域气象实况</h3>
              <p>实况反演自区域气象源，全部指标为「边界参考数据」，本模式无本地传感器真值。</p>
            </div>
            <span class="conf-tag" :class="`conf-${String(current?.confidence || 'cache').toLowerCase()}`">
              {{ current?.confidenceLabel || '—' }}
            </span>
          </div>
          <div class="mx-live">
            <article
              v-for="(c, i) in liveCards"
              :key="c.key"
              class="live-card mx-live-card"
              v-spring-reveal="{ delay: i * 40, y: 12 }"
              v-spring-hover="{ y: -2, scale: 1.01 }"
            >
              <div class="lc-head">
                <span class="lc-name"><Icon :name="c.icon" :size="15" />{{ c.name }}</span>
                <span class="conf-tag" :class="`conf-${String(c.confKey || 'cache').toLowerCase()}`">{{ c.conf }}</span>
              </div>
              <div class="lc-value">{{ plotValue(c.value, c.dec) }}<small>{{ c.unit }}</small></div>
              <svg class="mx-spark" viewBox="0 0 100 22" preserveAspectRatio="none" aria-hidden="true">
                <polyline :points="sparkPoints(c.series)" />
              </svg>
              <div class="lc-foot">
                <span>{{ c.extra }}</span>
                <span>{{ fmtDate(current?.time, 'time') }}</span>
              </div>
            </article>
          </div>
        </section>

        <section class="panel mx-daily-panel">
          <div class="panel-head">
            <div><h3>7 日逐日气象</h3><p>前 3 天为商业预报档，第 4 天起降为缓存兜底档，可信度逐日递减。</p></div>
          </div>
          <div class="mx-days">
            <article v-for="(d, i) in daily" :key="d.date" class="mx-day" v-spring-reveal="{ delay: i * 35, y: 10 }">
              <b>{{ d.label }}</b>
              <Icon :name="d.icon" :size="18" :anim="i === 0 ? 'breathe' : ''" :active="i === 0" />
              <span class="mx-day-temp">{{ plotValue(d.tempMax, 0) }}° / {{ plotValue(d.tempMin, 0) }}°</span>
              <span class="mx-day-rain"><Icon name="drop" :size="10" />{{ plotValue(d.precip, 1) }}mm</span>
              <em class="conf-tag" :class="`conf-${String(d.confidence).toLowerCase()}`">{{ d.confidenceLabel }}</em>
            </article>
          </div>
        </section>

        <section class="panel mx-chart-panel">
          <div class="panel-head">
            <div>
              <h3>气象时序 · 历史 + 未来 24h</h3>
              <p>实线为历史气象反演，虚线为未来预报；气温层附带半透明置信区间，越往后区间越宽。</p>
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
            :channels="chartChannels"
            :forecast-channels="chartForecast"
            :metric="metric"
            :anchor="field?.anchor || ''"
            :bands="[]"
            :thresholds="{}"
            :loading="loading"
            :height="290"
            indoor-label="历史气象反演"
          />
          <div class="mx-chart-foot">
            <span>数据源：{{ current?.source || '—' }}</span>
            <span>土壤墒情为简化水量平衡推算值</span>
            <span>{{ metric === 'TEMP' ? '置信区间随预报时效放宽' : '当前指标仅展示预报中值' }}</span>
          </div>
        </section>
      </div>

      <div class="mx-col-right">
        <section class="panel mx-stress-panel">
          <div class="panel-head">
            <div>
              <h3>大田胁迫模拟结果</h3>
              <p>仅使用区域气象驱动的样本，无温室传感器输入；概率已结合区域气象修正。</p>
            </div>
            <span class="level-pill" :class="`lv-${LEVEL_TONE[diagnosis?.stressLevel || 'NONE']}`">
              {{ LEVEL_TEXT[diagnosis?.stressLevel || 'NONE'] }}
            </span>
          </div>

          <div v-if="needLogin" class="mx-login-hint">
            <Icon name="shield" :size="16" />
            <div>
              <b>登录后可运行大田胁迫模拟</b>
              <p>胁迫诊断属于写操作，游客仅可查看左侧区域气象实况与时序。</p>
              <button type="button" class="btn primary sm" @click="openAuth('login', '运行大田胁迫模拟')">登录 / 注册</button>
            </div>
          </div>

          <div v-if="!needLogin" class="dx-metrics">
            <div><span>模型累积指数</span><b>{{ fmtNum(diagnosis?.accumulateIndex, 2) }}</b></div>
            <div><span>累积时长</span><b>{{ diagnosis?.accumulatedMinutes || 0 }} <small>分钟</small></b></div>
            <div><span>主导胁迫</span><b class="as-text">{{ dominant && dominant.level !== 'NONE' ? dominant.name : '未形成胁迫' }}</b></div>
            <div><span>驱动样本</span><b>{{ field?.rows?.length || 0 }} <small>×4 指标</small></b></div>
          </div>

          <div v-if="!needLogin" class="mx-risks">
            <div class="rx-head"><span>胁迫风险列表</span><em>按风险权重排序</em></div>
            <button
              v-for="(r, i) in riskRows"
              :key="r.code"
              type="button"
              class="mx-risk"
              :class="[`lv-${LEVEL_TONE[r.level]}`, { top: i === 0 && r.level !== 'NONE' }]"
              :style="{ '--w': Math.round(r.probability * 100) / 100 }"
              v-spring-reveal="{ delay: 80 + i * 45, y: 10 }"
              @click="openRisk(r)"
            >
              <div class="mx-risk-top">
                <span class="mx-risk-name"><Icon :name="r.icon" :size="13" />{{ r.name }}</span>
                <span class="mx-risk-level">{{ LEVEL_TEXT[r.level] }}</span>
              </div>
              <div class="mx-risk-bar"><i :class="`fill-${LEVEL_TONE[r.level]}`"></i></div>
              <div class="mx-risk-meta">
                <span>概率 {{ Math.round(r.probability * 100) }}%</span>
                <span>累积指数 {{ fmtNum(r.accumulateIndex, 1) }}</span>
                <span>{{ r.minutes }} 分钟</span>
              </div>
              <div class="mx-risk-window"><Icon name="clock" :size="10" />{{ r.window }}</div>
              <div v-if="r.level !== 'NONE'" class="mx-risk-reason">
                {{ Math.round(r.baseProbability * 100) }}% → {{ Math.round(r.probability * 100) }}%（{{ r.factor }}×）· {{ r.reason }}
              </div>
            </button>
          </div>

          <div v-if="!needLogin" class="rx-block">
            <div class="rx-head"><span>分级大田农事处方</span><em>{{ prescriptions.length }} 项</em></div>
            <div v-if="!prescriptions.length" class="empty-inline">当前等级较低，无需强制执行处方</div>
            <ul v-else class="mx-rx">
              <li v-for="(p, i) in prescriptions" :key="i">{{ p }}</li>
            </ul>
          </div>

          <p class="mx-disclaimer">
            <Icon name="info" :size="12" />
            本模式为露天大田模拟：无本地传感器、无温室围护参数，土壤墒情由降水与蒸散推算，结果仅作参考。
          </p>
        </section>
      </div>
    </div>

    <section class="panel mx-sync">
      <div class="mx-sync-main">
        <h3>同步至环境推演</h3>
        <p>
          把 {{ spotLabel }} 的区域气象边界参数灌入 agri-env-forecast 推演服务，为该地区地块生成
          「保守 / 节能 / 优先保作物」三套调控预案；概率同步按区域气象修正。
        </p>
        <div v-if="planNotes.length" class="mx-sync-notes">
          <span v-for="n in planNotes" :key="n.planType" class="mx-note" :class="`trig-${n.trigger.toLowerCase()}`">
            <b>{{ n.planTypeLabel }}</b>{{ n.note }}
          </span>
        </div>
      </div>
      <button type="button" class="btn primary" @click="syncToForecast">
        <Icon name="arrow-right" :size="15" />同步至环境推演
      </button>
    </section>

    <!-- 抽屉式详情面板：上滑展开、下滑退场 -->
    <transition name="mx-drawer">
      <aside v-if="drawer" class="mx-detail" @pointerdown="drawerDown" @pointermove="drawerMove" @pointerup="drawerUp">
        <span class="mx-detail-handle"></span>
        <div class="mx-detail-head">
          <b><Icon :name="drawer.icon" :size="14" />{{ drawer.name }} · {{ LEVEL_TEXT[drawer.level] }}</b>
          <button type="button" class="link-btn" @click="drawer = null">关闭</button>
        </div>
        <div class="mx-detail-grid">
          <div><span>风险概率</span><b>{{ Math.round(drawer.probability * 100) }}%</b></div>
          <div><span>修正因子</span><b>{{ drawer.factor }}×</b></div>
          <div><span>累积指数</span><b>{{ fmtNum(drawer.accumulateIndex, 2) }}</b></div>
          <div><span>累积时长</span><b>{{ drawer.minutes }} 分钟</b></div>
          <div><span>峰值 / 阈值</span><b>{{ fmtNum(drawer.peak, 1) }} / {{ fmtNum(drawer.threshold, 1) }}</b></div>
          <div><span>预胁迫窗口</span><b class="as-text">{{ drawer.window }}</b></div>
        </div>
        <p class="mx-detail-reason">{{ drawer.reason || '该胁迫类型在当前窗口未触发，保持常规观测。' }}</p>
        <p class="mx-detail-tip">下滑抽屉或点击关闭可退场</p>
      </aside>
    </transition>
  </section>
</template>

<style scoped>
.meteo-view {
  padding-bottom: 24px;
}
.mx-search {
  display: flex;
  align-items: flex-end;
  gap: 10px;
  flex-wrap: wrap;
  padding: 12px 14px;
  margin-bottom: 14px;
}
.mx-field {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}
.mx-field > span {
  font-size: 9.5px;
  color: var(--faint);
  letter-spacing: 0.02em;
}
.mx-field.narrow {
  width: 84px;
}
.mx-field input,
.mx-field select {
  height: 30px;
  border: 1px solid var(--line);
  background: var(--surface-solid);
  color: var(--ink);
  border-radius: 9px;
  padding: 0 9px;
  font-size: 11.5px;
  outline: none;
  font-family: var(--font-num);
}
.mx-field input:focus,
.mx-field select:focus {
  border-color: var(--brand);
}
.mx-input {
  position: relative;
  display: flex;
  align-items: center;
  color: var(--faint);
}
.mx-input svg,
.mx-input :deep(.app-icon) {
  position: absolute;
  left: 9px;
}
.mx-input input {
  height: 30px;
  width: 236px;
  padding-left: 30px;
}
.mx-spots {
  flex-basis: 100%;
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
  padding-top: 4px;
  border-top: 1px dashed var(--line-soft);
}
.mx-spots-label {
  font-size: 9.5px;
  color: var(--faint);
}
.mx-spot {
  border: 1px solid var(--line-soft);
  background: var(--surface-2);
  color: var(--muted);
  border-radius: 999px;
  padding: 3px 9px;
  font-size: 10px;
  cursor: pointer;
}
.mx-spot.on {
  border-color: var(--brand);
  color: var(--brand-deep);
  background: var(--brand-soft);
}

.mx-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.42fr) minmax(0, 1fr);
  gap: 14px;
  align-items: start;
}
.mx-col-left,
.mx-col-right {
  display: flex;
  flex-direction: column;
  gap: 14px;
  min-width: 0;
}

.mx-live {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 10px;
}
.mx-live-card {
  cursor: default;
  background-image: linear-gradient(150deg, rgba(255, 255, 255, 0.62), rgba(255, 255, 255, 0.24));
}
.mx-live-card .lc-value {
  font-size: 23px;
}
.mx-spark {
  display: block;
  width: 100%;
  height: 22px;
}
.mx-spark polyline {
  fill: none;
  stroke: var(--brand);
  stroke-width: 1.4;
  stroke-linecap: round;
  opacity: 0.75;
}

.mx-days {
  display: grid;
  grid-template-columns: repeat(7, minmax(0, 1fr));
  gap: 8px;
}
.mx-day {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  padding: 9px 6px;
  border-radius: 11px;
  border: 1px solid var(--line-soft);
  background: var(--surface-solid);
  color: var(--text);
}
.mx-day b {
  font-size: 10.5px;
}
.mx-day-temp {
  font-family: var(--font-num);
  font-size: 10.5px;
  color: var(--ink);
}
.mx-day-rain {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  font-size: 9px;
  color: var(--blue);
}
.mx-day em {
  font-style: normal;
  font-size: 8px;
  padding: 1px 4px;
}
.mx-chart-foot {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 8px;
  font-size: 9.5px;
  color: var(--faint);
}

.mx-risks {
  display: flex;
  flex-direction: column;
  gap: 7px;
  margin-top: 10px;
}
.mx-login-hint {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  margin-top: 10px;
  padding: 12px;
  border-radius: 11px;
  border: 1px dashed var(--line);
  background: var(--surface-2);
  color: var(--muted);
}
.mx-login-hint b {
  font-size: 11.5px;
  color: var(--ink);
}
.mx-login-hint p {
  margin: 2px 0 8px;
  font-size: 10px;
  line-height: 1.5;
}
.mx-risk {
  position: relative;
  text-align: left;
  border: 1px solid var(--line-soft);
  border-left: 3px solid var(--line-strong);
  border-radius: 10px;
  background: var(--surface-solid);
  padding: 8px 10px;
  display: flex;
  flex-direction: column;
  gap: 5px;
  cursor: pointer;
  transition: transform 0.24s var(--ease-out), box-shadow 0.2s var(--ease-out), border-color 0.2s var(--ease-out);
}
.mx-risk:hover {
  box-shadow: var(--shadow-sm);
  transform: translateY(-1px);
}
/* 风险权重越高，卡片按权重轻微放大并高亮 */
.mx-risk.top {
  transform: scale(calc(1 + var(--w) * 0.02));
  box-shadow: var(--shadow-sm);
}
.mx-risk.lv-danger {
  border-left-color: var(--danger);
  background: linear-gradient(150deg, var(--surface-solid), rgba(220, 138, 124, 0.1));
}
.mx-risk.lv-warn {
  border-left-color: var(--warn);
  background: linear-gradient(150deg, var(--surface-solid), rgba(215, 162, 100, 0.09));
}
.mx-risk.lv-watch {
  border-left-color: var(--blue);
}
.mx-risk.lv-ok {
  border-left-color: rgba(47, 133, 101, 0.4);
}
.mx-risk-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.mx-risk-name {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 11.5px;
  font-weight: 650;
  color: var(--ink);
}
.mx-risk-level {
  font-size: 9px;
  padding: 1px 6px;
  border-radius: 999px;
  background: var(--surface-3);
  color: var(--muted);
}
.mx-risk.lv-danger .mx-risk-level {
  color: var(--danger);
  background: var(--rose-soft);
}
.mx-risk.lv-warn .mx-risk-level {
  color: var(--warn);
  background: var(--amber-soft);
}
.mx-risk-bar {
  height: 4px;
  border-radius: 999px;
  background: var(--surface-3);
  overflow: hidden;
}
.mx-risk-bar i {
  display: block;
  height: 100%;
  width: calc(var(--w) * 100%);
  border-radius: 999px;
  transition: width 0.5s var(--ease-out);
}
.mx-risk-bar .fill-danger {
  background: linear-gradient(90deg, var(--warn), var(--danger));
}
.mx-risk-bar .fill-warn {
  background: linear-gradient(90deg, var(--brand), var(--warn));
}
.mx-risk-bar .fill-watch {
  background: linear-gradient(90deg, var(--brand), var(--blue));
}
.mx-risk-bar .fill-ok {
  background: var(--line-strong);
}
.mx-risk-meta {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
  font-size: 9.5px;
  color: var(--muted);
  font-family: var(--font-num);
}
.mx-risk-window {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  font-size: 9px;
  color: var(--faint);
}
.mx-risk-reason {
  font-size: 9px;
  line-height: 1.45;
  color: var(--faint);
  padding-top: 3px;
  border-top: 1px dashed var(--line-soft);
}
.mx-rx {
  margin: 0;
  padding-left: 15px;
  display: flex;
  flex-direction: column;
  gap: 3px;
}
.mx-rx li {
  font-size: 10.5px;
  color: var(--muted);
  line-height: 1.5;
}
.mx-disclaimer {
  display: flex;
  align-items: flex-start;
  gap: 5px;
  margin-top: 10px;
  padding-top: 8px;
  border-top: 1px solid var(--line-soft);
  font-size: 9.5px;
  line-height: 1.5;
  color: var(--faint);
}

.mx-sync {
  display: flex;
  align-items: center;
  gap: 18px;
  margin-top: 14px;
  padding: 14px 16px;
  background-image: linear-gradient(120deg, rgba(255, 255, 255, 0.6), rgba(71, 120, 138, 0.08));
}
.mx-sync-main {
  flex: 1;
  min-width: 0;
}
.mx-sync-main h3 {
  font-family: var(--font-serif);
  font-size: 15px;
  color: var(--ink);
}
.mx-sync-main p {
  margin-top: 3px;
  font-size: 10.5px;
  line-height: 1.55;
  color: var(--muted);
}
.mx-sync-notes {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 8px;
}
.mx-note {
  font-size: 9.5px;
  line-height: 1.4;
  padding: 4px 8px;
  border-radius: 8px;
  background: var(--surface-2);
  border: 1px solid var(--line-soft);
  color: var(--muted);
  max-width: 320px;
}
.mx-note b {
  margin-right: 5px;
  color: var(--brand-deep);
}
.mx-note.trig-rain {
  border-color: var(--blue-soft);
  background: var(--blue-soft);
}
.mx-note.trig-heat {
  border-color: var(--amber-soft);
  background: var(--amber-soft);
}

.mx-detail {
  position: fixed;
  right: 26px;
  bottom: 22px;
  width: 360px;
  z-index: 40;
  padding: 10px 14px 12px;
  border-radius: 16px;
  border: 1px solid var(--line);
  background: rgba(251, 252, 249, 0.96);
  backdrop-filter: blur(16px) saturate(1.1);
  box-shadow: var(--shadow-lg);
  touch-action: none;
}
[data-theme='dark'] .mx-detail {
  background: rgba(17, 29, 23, 0.96);
}
.mx-detail-handle {
  display: block;
  width: 36px;
  height: 3px;
  border-radius: 999px;
  background: var(--line-strong);
  margin: 0 auto 8px;
}
.mx-detail-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
  color: var(--ink);
}
.mx-detail-head b {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}
.mx-detail-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 6px;
  margin-top: 8px;
}
.mx-detail-grid > div {
  padding: 6px 8px;
  border-radius: 8px;
  background: var(--surface-2);
  border: 1px solid var(--line-soft);
  display: flex;
  flex-direction: column;
  gap: 1px;
}
.mx-detail-grid span {
  font-size: 9px;
  color: var(--faint);
}
.mx-detail-grid b {
  font-size: 12px;
  color: var(--ink);
  font-family: var(--font-num);
}
.mx-detail-grid b.as-text {
  font-family: var(--font-sans);
  font-size: 10.5px;
}
.mx-detail-reason {
  margin-top: 8px;
  font-size: 10px;
  line-height: 1.5;
  color: var(--muted);
}
.mx-detail-tip {
  margin-top: 6px;
  font-size: 9px;
  color: var(--faint);
  text-align: right;
}
.mx-drawer-enter-active,
.mx-drawer-leave-active {
  transition: transform 0.28s var(--ease-out), opacity 0.24s var(--ease-out);
}
.mx-drawer-enter-from,
.mx-drawer-leave-to {
  transform: translateY(24px);
  opacity: 0;
}

@media (max-width: 1320px) {
  .mx-grid {
    grid-template-columns: minmax(0, 1fr);
  }
  .mx-days {
    grid-template-columns: repeat(4, minmax(0, 1fr));
  }
}
@media (max-width: 860px) {
  .mx-live {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .mx-days {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
  .mx-detail {
    left: 12px;
    right: 12px;
    width: auto;
  }
}
</style>