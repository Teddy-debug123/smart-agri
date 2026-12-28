<script setup>
import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import PageHead from '../components/PageHead.vue';
import LiquidGlass from '../components/LiquidGlass.vue';
import SegmentedControl from '../components/SegmentedControl.vue';
import Pager from '../components/Pager.vue';
import TraceRail from '../components/TraceRail.vue';
import DismissPanel from '../components/DismissPanel.vue';
import StatusTag from '../components/StatusTag.vue';
import Icon from '../components/Icon.vue';
import StatCard from '../components/StatCard.vue';
import * as api from '../api';
import { auth } from '../store/auth';
import { useToast } from '../composables/useToast';
import { trackTask } from '../composables/useTasks';
import { useMorph } from '../motion/morph';
import { farmTypeText, fmtDate, fmtNum, shortHash, riskStage } from '../utils/format';

const route = useRoute();
const router = useRouter();
const { toast } = useToast();
const { go: morphGo } = useMorph();

const records = ref([]);
const total = ref(0);
const page = ref(1);
const pages = ref(1);
const pageSize = 6;
const loadingList = ref(true);
const refreshing = ref(false);
const keyword = ref('');
const farmType = ref('');
const selectedParcelId = ref(null);
const baseline = ref(null);
const snapshots = ref([]);
const assessments = ref([]);
const detailLoading = ref(false);
const activeTab = ref('baseline');
const detailRef = ref(null);
const showCreate = ref(false);
const creating = ref(false);
const detailCache = new Map();
let listToken = 0;
let detailToken = 0;
let searchTimer = 0;

const form = reactive({
  name: '',
  area: '',
  cropType: '',
  farmType: '2',
  soilType: '壤土',
  irrigationType: '水肥一体化',
  address: '',
  longitude: '',
  latitude: ''
});

const farmTypeOptions = [
  { value: '', label: '全部类型' },
  { value: '1', label: '大田' },
  { value: '2', label: '大棚' },
  { value: '3', label: '果园' }
];
const tabs = [
  { value: 'baseline', label: '资源基线', icon: 'layers' },
  { value: 'snapshots', label: '快照溯源', icon: 'history' }
];

const latestAssessments = computed(() => {
  const m = {};
  [...assessments.value]
    .sort((a, b) => Number(a.id || 0) - Number(b.id || 0))
    .forEach((a) => (m[a.parcelId] = a));
  return Object.values(m);
});

const selectedParcel = computed(() => {
  const inList = records.value.find((p) => String(p.id) === String(selectedParcelId.value));
  if (inList) return inList;
  const bp = baseline.value?.parcel;
  if (bp && String(bp.id) === String(selectedParcelId.value)) return bp;
  return null;
});
const selectedAssess = computed(() => latestAssessments.value.find((a) => Number(a.parcelId) === Number(selectedParcelId.value)) || null);
const soil = computed(() => baseline.value?.soilProfile || null);
const weather = computed(() => baseline.value?.weatherLatest || null);
const envStats = computed(() => Object.values(baseline.value?.envStats || {}));
const snapList = computed(() => (Array.isArray(snapshots.value) ? snapshots.value : []));

const totalArea = computed(() => records.value.reduce((s, p) => s + Number(p.area || 0), 0));
const cropCount = computed(() => new Set(records.value.map((p) => p.cropType).filter(Boolean)).size);
const snapCount = computed(() => snapList.value.length);

const traceSteps = computed(() => [
  { label: '资源基线', service: 'agri-resource', icon: 'layers', status: 'done', hint: '当前查看资源基线' },
  {
    label: '数据快照',
    service: 'resource-snapshot',
    icon: 'history',
    status: baseline.value?.snapshotId ? 'done' : 'pending',
    hint: '查看快照与校验摘要'
  },
  {
    label: '适宜性评估',
    service: 'agri-suitability',
    icon: 'spark',
    status: selectedAssess.value ? (selectedAssess.value.riskLevel === 'HIGH' ? 'warn' : 'done') : 'pending',
    hint: selectedAssess.value ? '查看该地块评估结果' : '发起首次适宜性评估',
    clickable: true
  }
]);

async function loadAssessments() {
  try {
    const res = await api.listAssessments({ page: 1, size: 50 });
    assessments.value = res?.records || [];
  } catch (e) {
    assessments.value = [];
  }
}

async function loadDetail(id, force = false) {
  if (!id) {
    baseline.value = null;
    snapshots.value = [];
    return;
  }
  const key = String(id);
  if (!force && detailCache.has(key)) {
    const cached = detailCache.get(key);
    baseline.value = cached.baseline;
    snapshots.value = cached.snapshots;
    return;
  }
  const token = ++detailToken;
  detailLoading.value = true;
  try {
    const [b, s] = await Promise.all([api.getParcelBaseline(id), api.listParcelSnapshots(id, 6)]);
    if (token !== detailToken) return;
    baseline.value = b;
    snapshots.value = s || [];
    detailCache.set(key, { baseline: b, snapshots: snapshots.value });
  } catch (e) {
    if (token === detailToken) {
      baseline.value = null;
      snapshots.value = [];
      toast('资源基线加载失败：' + e.message, 'error');
    }
  } finally {
    if (token === detailToken) detailLoading.value = false;
  }
}

async function loadList({ preserve = true } = {}) {
  const token = ++listToken;
  loadingList.value = true;
  try {
    const res = await api.listParcels({
      page: page.value,
      size: pageSize,
      keyword: keyword.value,
      farmType: farmType.value
    });
    if (token !== listToken) return;
    records.value = res?.records || [];
    total.value = res?.total || 0;
    pages.value = Math.max(1, res?.pages || 1);
    if (page.value > pages.value) {
      page.value = pages.value;
      return loadList({ preserve });
    }
    if (!preserve || !records.value.some((p) => String(p.id) === String(selectedParcelId.value))) {
      selectedParcelId.value = records.value[0]?.id ?? null;
    }
    if (selectedParcelId.value) await loadDetail(selectedParcelId.value);
  } catch (e) {
    if (token === listToken) toast('地块台账加载失败：' + e.message, 'error');
  } finally {
    if (token === listToken) loadingList.value = false;
  }
}

function selectParcel(id) {
  if (String(selectedParcelId.value) === String(id)) return;
  selectedParcelId.value = id;
  router.replace({ query: { ...route.query, parcel: String(id) } }).catch(() => {});
  loadDetail(id);
}

function goPage(p) {
  if (p === page.value) return;
  page.value = p;
  loadList();
}

function syncList() {
  if (refreshing.value) return;
  refreshing.value = true;
  trackTask(
    {
      title: '同步资源台账',
      subtitle: 'agri-resource · 分页台账与基线缓存',
      service: 'agri-resource',
      kind: 'sync',
      route: '/resource',
      steps: ['agri-gateway · 路由编排', 'agri-resource · 拉取地块分页台账', '本地 · 重建资源视图缓存'],
      completeMessage: '资源台账已同步'
    },
    async ({ update }) => {
      update(35);
      detailCache.clear();
      await Promise.all([loadList(), loadAssessments()]);
      update(90);
    }
  )
    .then(() => toast('资源台账已同步', 'success'))
    .catch((e) => toast('同步失败：' + e.message, 'error'))
    .finally(() => {
      refreshing.value = false;
    });
}

function makeSnapshot() {
  const p = selectedParcel.value;
  if (!p) return;
  trackTask(
    {
      title: `生成快照 · ${p.name}`,
      subtitle: `地块 #${p.id} · 资源基线固化`,
      service: 'agri-resource',
      kind: 'snapshot',
      route: '/resource',
      query: { parcel: String(p.id) },
      steps: ['agri-resource · 聚合土壤与气象基线', 'agri-resource · 生成快照编号与校验摘要', '本地 · 刷新快照时间线'],
      completeMessage: '资源快照已固化'
    },
    async ({ update }) => {
      update(42);
      const snap = await api.createParcelSnapshot(p.id);
      update(78);
      await loadDetail(p.id, true);
      activeTab.value = 'snapshots';
      return snap;
    }
  )
    .then(() => toast('已生成新的资源快照', 'success'))
    .catch((e) => toast('快照生成失败：' + e.message, 'error'));
}

function assessFrom(el, parcel) {
  const p = parcel || selectedParcel.value;
  if (!p) return;
  const moved = morphGo(
    { path: '/suitability', query: { parcel: String(p.id) } },
    {
      el: el || detailRef.value || null,
      key: `parcel-${p.id}`,
      title: p.name,
      meta: `${p.cropType || '未定作物'} · 适宜性评估`,
      tone: 'green',
      icon: 'spark'
    }
  );
  if (!moved) router.push({ path: '/suitability', query: { parcel: String(p.id) } });
}

function handleTrace(step, i) {
  if (i === 2) assessFrom(detailRef.value);
  else if (i === 1) activeTab.value = 'snapshots';
  else activeTab.value = 'baseline';
}

function openCreate() {
  Object.assign(form, {
    name: '',
    area: '',
    cropType: '',
    farmType: '2',
    soilType: '壤土',
    irrigationType: '水肥一体化',
    address: '',
    longitude: '',
    latitude: ''
  });
  showCreate.value = true;
}

async function submitCreate() {
  if (creating.value) return;
  const name = form.name.trim();
  const area = Number(form.area);
  if (!name) return toast('请填写地块名称', 'warn');
  if (!Number.isFinite(area) || area <= 0) return toast('地块面积必须大于 0', 'warn');
  creating.value = true;
  try {
    const created = await trackTask(
      {
        title: `新增地块 · ${name}`,
        subtitle: '台账写入并生成首版资源快照',
        service: 'agri-resource',
        kind: 'sync',
        route: '/resource',
        steps: ['agri-resource · 校验字段并分配地块编码', 'agri-resource · 写入资源主数据', 'agri-resource · 固化首版基线快照'],
        completeMessage: '地块台账已创建'
      },
      async ({ update }) => {
        update(28);
        const body = {
          name,
          area,
          cropType: form.cropType.trim() || null,
          farmType: Number(form.farmType),
          soilType: form.soilType.trim() || null,
          irrigationType: form.irrigationType.trim() || null,
          address: form.address.trim() || null,
          longitude: form.longitude !== '' ? Number(form.longitude) : null,
          latitude: form.latitude !== '' ? Number(form.latitude) : null,
          status: 1,
          userId: auth.user?.id || 1,
          farmId: null
        };
        const res = await api.createParcel(body);
        update(82);
        return res;
      }
    );
    showCreate.value = false;
    detailCache.clear();
    page.value = 1;
    keyword.value = '';
    farmType.value = '';
    selectedParcelId.value = created.id;
    router.replace({ query: { ...route.query, parcel: String(created.id) } }).catch(() => {});
    await Promise.all([loadList({ preserve: true }), loadAssessments()]);
    await loadDetail(created.id, true);
    toast(`地块「${created.name}」已创建并生成快照`, 'success');
  } catch (e) {
    toast('新增失败：' + e.message, 'error');
  } finally {
    creating.value = false;
  }
}

watch(farmType, () => {
  page.value = 1;
  loadList();
});

watch(keyword, () => {
  clearTimeout(searchTimer);
  searchTimer = setTimeout(() => {
    page.value = 1;
    loadList();
  }, 320);
});

watch(
  () => route.query.parcel,
  (val) => {
    if (!val) return;
    if (String(val) !== String(selectedParcelId.value)) {
      selectedParcelId.value = /^\d+$/.test(String(val)) ? Number(val) : val;
      loadDetail(val);
    }
  }
);

onMounted(async () => {
  if (route.query.parcel) {
    selectedParcelId.value = /^\d+$/.test(String(route.query.parcel)) ? Number(route.query.parcel) : route.query.parcel;
  }
  await Promise.all([loadList({ preserve: true }), loadAssessments()]);
});
</script>

<template>
  <section class="view resource-view">
    <PageHead
      eyebrow="AGRI RESOURCE LEDGER · SINGLE SOURCE OF TRUTH"
      title="农业资源台账"
      desc="agri-resource 维护地块主数据、土壤与气象基线、资源快照；变更通过版本号与 traceId 全程可追溯，并向 agri-suitability 提供统一评估基线。"
      service="agri-resource"
      icon="layers"
    >
      <template #meta>
        <span class="meta-chip"><i class="live-dot"></i>共 {{ total }} 个地块 · 当前页 {{ records.length }} 个</span>
        <span class="meta-chip"><Icon name="history" :size="13" />基线版本 {{ shortHash(baseline?.dataVersion, 12) }}</span>
        <span class="meta-chip"><Icon name="shield" :size="13" />乐观锁 · 快照留痕</span>
      </template>
      <template #actions>
        <button type="button" class="btn ghost" :disabled="refreshing" @click="syncList">
          <Icon name="refresh" :size="15" :active="refreshing" anim="pulse" /> 同步台账
        </button>
        <button type="button" class="btn primary" @click="openCreate">
          <Icon name="plus" :size="15" /> 新增地块
        </button>
      </template>
    </PageHead>

    <div class="cards cards-4">
      <StatCard label="台账地块" icon="farm" :value="total" unit="块" :sub="`当前筛选 ${records.length} 个 · 覆盖 ${cropCount} 类作物`" :delay="0" />
      <StatCard label="当前页面积" icon="layers" tone="blue" :value="fmtNum(totalArea, 1)" unit="亩" :sub="`平均 ${records.length ? fmtNum(totalArea / records.length, 1) : '0.0'} 亩 / 地块`" :delay="50" />
      <StatCard label="资源快照" icon="history" tone="amber" :value="snapCount || '-'" unit="条" :sub="snapList[0] ? `最新 ${fmtDate(snapList[0].createTime)}` : '暂无快照记录'" :delay="100" />
      <StatCard label="评估覆盖" icon="spark" :value="latestAssessments.length" unit="块" :progress="total ? Math.round((latestAssessments.length / Math.max(total, 1)) * 100) : 0" stage="complete" :sub="`agri-suitability 已回写绑定`" :delay="150" />
    </div>

    <div class="resource-grid">
      <div class="resource-left">
        <LiquidGlass variant="panel" :radius="18" :deform="0.55" class="filter-bar">
          <div class="filter-inner">
            <label class="search-box">
              <Icon name="search" :size="15" />
              <input v-model="keyword" type="search" placeholder="搜索地块名称 / 编码 / 地址" aria-label="搜索地块" />
              <span v-if="keyword" class="search-clear" @click="keyword = ''"><Icon name="close" :size="12" /></span>
            </label>
            <SegmentedControl v-model="farmType" :options="farmTypeOptions" size="sm" aria-label="地块类型筛选" />
            <span class="filter-count">{{ total }} 个结果</span>
          </div>
        </LiquidGlass>

        <div class="parcel-card-grid" :class="{ 'is-loading': loadingList }">
          <article
            v-for="(p, i) in records"
            :key="p.id"
            class="parcel-card"
            :class="{ active: String(p.id) === String(selectedParcelId) }"
            tabindex="0"
            role="button"
            :aria-pressed="String(p.id) === String(selectedParcelId)"
            v-spring-reveal="{ delay: i * 45, y: 14, scale: 0.98 }"
            v-spring-hover="{ y: -3, scale: 1.01 }"
            @click="selectParcel(p.id)"
            @keydown.enter="selectParcel(p.id)"
          >
            <div class="pc-head">
              <span class="tag"><i class="tag-dot"></i>{{ p.cropType || '未定作物' }}</span>
              <span class="pc-type">{{ farmTypeText[p.farmType] || '其他' }}</span>
              <span v-if="latestAssessments.find((a) => a.parcelId === p.id)" class="pc-score" :class="riskStage(latestAssessments.find((a) => a.parcelId === p.id).riskLevel)">
                {{ fmtNum(latestAssessments.find((a) => a.parcelId === p.id).totalScore, 1) }} 分
              </span>
            </div>
            <h4>{{ p.name }}</h4>
            <p class="pc-addr"><Icon name="map-pin" :size="12" />{{ p.address || '暂无地址信息' }}</p>
            <div class="pc-stats">
              <span><b>{{ fmtNum(p.area, 1) }}</b><em>亩</em></span>
              <span><b>{{ p.soilType || '—' }}</b><em>土壤</em></span>
              <span><b>{{ p.irrigationType || '—' }}</b><em>灌溉</em></span>
            </div>
            <div class="pc-foot">
              <span>{{ p.parcelNo }}</span>
              <span class="pc-go">查看基线 <Icon name="arrow-right" :size="12" /></span>
            </div>
          </article>
          <div v-if="!records.length && !loadingList" class="empty-state span-2">
            <Icon name="search" :size="24" />
            <p>没有符合条件的地块，试试调整关键字或类型筛选。</p>
            <button type="button" class="btn ghost sm" @click="keyword = ''; farmType = ''">重置筛选</button>
          </div>
        </div>

        <div class="list-foot">
          <span class="list-hint">拖动页码轨道可切换上一页 / 下一页，边界带橡皮筋阻尼。</span>
          <Pager :page="page" :pages="pages" :total="total" @change="goPage" />
        </div>
      </div>

      <aside class="resource-detail-wrap">
        <div
          ref="detailRef"
          class="panel resource-detail"
          v-morph-target="'parcel-' + (selectedParcel ? selectedParcel.id : '')"
        >
          <template v-if="selectedParcel">
            <div class="rd-head">
              <div>
                <span class="snap-eyebrow">PARCEL LEDGER · {{ selectedParcel.parcelNo }}</span>
                <h3>{{ selectedParcel.name }}</h3>
                <p><Icon name="map-pin" :size="13" />{{ selectedParcel.address || '暂无地址信息' }}</p>
              </div>
              <div class="rd-version">
                <span>v{{ selectedParcel.version ?? 1 }}</span>
                <small>{{ selectedParcel.source || 'MANUAL' }}</small>
              </div>
            </div>

            <div class="snap-tags">
              <span class="tag"><i class="tag-dot"></i>{{ selectedParcel.cropType || '未定作物' }}</span>
              <span class="tag gray">{{ farmTypeText[selectedParcel.farmType] || '其他' }}</span>
              <span class="tag gray">{{ selectedParcel.soilType || '未登记土壤' }}</span>
              <span class="tag gray">{{ selectedParcel.irrigationType || '常规灌溉' }}</span>
              <StatusTag :type="selectedParcel.status === 1 ? 'online' : 'offline'" />
            </div>

            <div class="snap-actions top">
              <button type="button" class="btn primary sm" @click="assessFrom($event)">
                <Icon name="spark" :size="14" /> {{ selectedAssess ? '查看适宜性评估' : '发起适宜性评估' }}
                <Icon name="arrow-right" :size="13" />
              </button>
              <button type="button" class="btn ghost sm" @click="makeSnapshot">
                <Icon name="history" :size="14" /> 生成快照
              </button>
            </div>

            <div class="rd-tabs">
              <SegmentedControl v-model="activeTab" :options="tabs" size="sm" aria-label="资源详情视图" />
            </div>

            <div v-if="detailLoading" class="detail-loading">
              <span class="spinner"></span> 正在聚合资源基线…
            </div>

            <div v-else-if="activeTab === 'baseline'" class="rd-pane">
              <div class="rd-section-head">
                <span><Icon name="drop" :size="14" /> 土壤理化基线</span>
                <em v-if="soil">{{ soil.samplingDepth }} · {{ fmtDate(soil.samplingTime, 'date') }}</em>
              </div>
              <div v-if="soil" class="soil-grid">
                <div class="soil-cell"><span>pH</span><b>{{ fmtNum(soil.ph, 2) }}</b><i>酸碱度</i></div>
                <div class="soil-cell"><span>有机质</span><b>{{ fmtNum(soil.organicMatter, 1) }}<small>%</small></b><i>OM</i></div>
                <div class="soil-cell"><span>碱解氮</span><b>{{ fmtNum(soil.nitrogen, 0) }}<small>mg/kg</small></b><i>N</i></div>
                <div class="soil-cell"><span>有效磷</span><b>{{ fmtNum(soil.phosphorus, 0) }}<small>mg/kg</small></b><i>P</i></div>
                <div class="soil-cell"><span>速效钾</span><b>{{ fmtNum(soil.potassium, 0) }}<small>mg/kg</small></b><i>K</i></div>
                <div class="soil-cell"><span>土壤含水率</span><b>{{ fmtNum(soil.moisture, 1) }}<small>%</small></b><i>MOIST</i></div>
              </div>
              <div v-else class="empty-inline">该地块暂无土壤采样记录</div>

              <div class="rd-section-head">
                <span><Icon name="cloud" :size="14" /> 最新气象观测</span>
                <em v-if="weather">{{ fmtDate(weather.collectTime) }}</em>
              </div>
              <div v-if="weather" class="weather-strip">
                <div><span>温度</span><b>{{ fmtNum(weather.temperature, 1) }}<small>℃</small></b></div>
                <div><span>湿度</span><b>{{ fmtNum(weather.humidity, 1) }}<small>%</small></b></div>
                <div><span>光照</span><b>{{ fmtNum(weather.lightIntensity, 0) }}<small>lux</small></b></div>
                <div><span>CO₂</span><b>{{ fmtNum(weather.co2, 0) }}<small>ppm</small></b></div>
                <div><span>风速</span><b>{{ fmtNum(weather.windSpeed, 1) }}<small>m/s</small></b></div>
                <div><span>降雨</span><b>{{ fmtNum(weather.rainfall, 1) }}<small>mm</small></b></div>
              </div>
              <div v-else class="empty-inline">该地块暂无气象观测记录</div>

              <div v-if="envStats.length" class="env-stat-list">
                <div v-for="s in envStats" :key="s.metricCode" class="env-stat-row">
                  <span class="es-name">{{ s.metricName }}</span>
                  <span class="es-val">最新 <b>{{ fmtNum(s.latestValue, 1) }}</b>{{ s.unit }}</span>
                  <span class="es-range">{{ fmtNum(s.minValue, 1) }} ~ {{ fmtNum(s.maxValue, 1) }} · {{ s.sampleCount }} 样本</span>
                </div>
              </div>

              <div class="rd-version-card">
                <div><span>数据版本</span><b>{{ baseline?.dataVersion || '—' }}</b></div>
                <div><span>最新快照</span><b>{{ baseline?.snapshotNo || '—' }}</b></div>
                <div><span>采集固化</span><b>{{ fmtDate(baseline?.capturedAt) }}</b></div>
              </div>
            </div>

            <div v-else class="rd-pane">
              <div class="rd-section-head">
                <span><Icon name="history" :size="14" /> 快照时间线</span>
                <em>共展示最近 {{ snapList.length }} 条</em>
              </div>
              <ol class="snap-timeline">
                <li v-for="(s, i) in snapList" :key="s.id" :class="{ latest: i === 0 }">
                  <span class="st-node"><i></i></span>
                  <div class="st-card">
                    <div class="st-head">
                      <b>{{ s.snapshotNo }}</b>
                      <span class="tag gray">v{{ s.version ?? 1 }}</span>
                    </div>
                    <div class="st-meta">
                      <span>校验 {{ shortHash(s.checksum, 14) }}</span>
                      <span>trace {{ shortHash(s.traceId, 10) }}</span>
                      <span>{{ s.source || 'BASELINE_FETCH' }}</span>
                    </div>
                    <small>{{ fmtDate(s.createTime) }}</small>
                  </div>
                </li>
                <li v-if="!snapList.length" class="empty-inline">暂无快照，点击「生成快照」固化当前基线。</li>
              </ol>
            </div>

            <div class="rd-trace">
              <TraceRail :steps="traceSteps" compact @select="handleTrace" />
            </div>
          </template>
          <div v-else class="empty-state">
            <Icon name="layers" :size="26" />
            <p>请选择左侧地块或地图上的地块查看资源基线。</p>
          </div>
        </div>
      </aside>
    </div>

    <!-- 新增地块表单（居中弹窗，支持拖拽退场） -->
    <DismissPanel
      v-model:open="showCreate"
      side="center"
      title="新增地块台账"
      eyebrow="AGRI-RESOURCE · COMMAND"
      subtitle="写入主数据并自动生成首版资源快照，支持乐观锁版本追溯。"
      width="560px"
    >
      <form class="parcel-form" @submit.prevent="submitCreate">
        <div class="form-grid">
          <label class="field span-2">
            <span>地块名称 <b>*</b></span>
            <input v-model="form.name" type="text" placeholder="例如：3 号水肥一体温室" maxlength="40" />
          </label>
          <label class="field">
            <span>面积（亩）<b>*</b></span>
            <input v-model="form.area" type="number" min="0.1" step="0.1" placeholder="12.5" />
          </label>
          <label class="field">
            <span>地块类型</span>
            <select v-model="form.farmType">
              <option value="1">大田</option>
              <option value="2">大棚</option>
              <option value="3">果园</option>
            </select>
          </label>
          <label class="field">
            <span>当前作物</span>
            <input v-model="form.cropType" type="text" placeholder="番茄 / 黄瓜 / 苹果" />
          </label>
          <label class="field">
            <span>土壤类型</span>
            <input v-model="form.soilType" type="text" placeholder="壤土 / 砂壤土" />
          </label>
          <label class="field">
            <span>灌溉方式</span>
            <input v-model="form.irrigationType" type="text" placeholder="滴灌 / 水肥一体化" />
          </label>
          <label class="field span-2">
            <span>地块地址</span>
            <input v-model="form.address" type="text" placeholder="青岛市黄岛区…" />
          </label>
          <label class="field">
            <span>经度（可选）</span>
            <input v-model="form.longitude" type="number" step="0.000001" placeholder="120.198" />
          </label>
          <label class="field">
            <span>纬度（可选）</span>
            <input v-model="form.latitude" type="number" step="0.000001" placeholder="35.965" />
          </label>
        </div>
        <div class="form-foot">
          <span class="form-hint"><Icon name="shield" :size="13" /> 提交后由 agri-resource 分配地块编码并固化首版快照</span>
          <div class="form-actions">
            <button type="button" class="btn ghost" @click="showCreate = false">取消</button>
            <button type="submit" class="btn primary" :disabled="creating">
              <Icon name="check" :size="15" /> {{ creating ? '写入中…' : '保存并生成快照' }}
            </button>
          </div>
        </div>
      </form>
    </DismissPanel>
  </section>
</template>
