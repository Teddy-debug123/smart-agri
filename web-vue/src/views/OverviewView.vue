<script setup>
import { computed, onMounted, ref, watch } from 'vue';
import { useRouter } from 'vue-router';
import PageHead from '../components/PageHead.vue';
import StatCard from '../components/StatCard.vue';
import StatusTag from '../components/StatusTag.vue';
import ScoreRing from '../components/ScoreRing.vue';
import VariableProgress from '../components/VariableProgress.vue';
import TraceRail from '../components/TraceRail.vue';
import Icon from '../components/Icon.vue';
import * as api from '../api';
import { useToast } from '../composables/useToast';
import { trackTask } from '../composables/useTasks';
import { useMorph } from '../motion/morph';
import { fmtDate, fmtNum, ratioInRange, riskStage, farmTypeText, shortHash } from '../utils/format';

const router = useRouter();
const { toast } = useToast();
const { go: morphGo } = useMorph();

const farms = ref([]);
const devices = ref([]);
const records = ref([]);
const parcels = ref([]);
const assessments = ref([]);
const summary = ref({});
const loading = ref(true);
const syncing = ref(false);
const lastUpdated = ref('');
const selectedParcelId = ref(null);
const envMetrics = ref([]);

const onlineCount = computed(() => devices.value.filter((d) => d.status === 1).length);
const onlinePct = computed(() => (devices.value.length ? Math.round((onlineCount.value / devices.value.length) * 100) : 0));
const unhandled = computed(() => records.value.filter((r) => r.status === 0).length);
const unhandledPct = computed(() => (records.value.length ? Math.round((unhandled.value / records.value.length) * 100) : 0));
const totalArea = computed(() => parcels.value.reduce((s, p) => s + Number(p.area || 0), 0));

const latestAssessments = computed(() => {
  const m = {};
  [...assessments.value]
    .sort((a, b) => Number(a.id || 0) - Number(b.id || 0))
    .forEach((a) => (m[a.parcelId] = a));
  return Object.values(m);
});
const avgScore = computed(() => {
  const list = latestAssessments.value;
  if (!list.length) return 0;
  return list.reduce((s, a) => s + Number(a.totalScore || 0), 0) / list.length;
});

const selectedParcel = computed(() => parcels.value.find((p) => String(p.id) === String(selectedParcelId.value)) || null);
const selectedAssess = computed(() => latestAssessments.value.find((a) => Number(a.parcelId) === Number(selectedParcelId.value)) || null);
const selectedAlerts = computed(() => records.value.filter((r) => selectedParcel.value && r.farmId === selectedParcel.value.farmId));
const selectedDevices = computed(() => {
  if (!selectedParcel.value) return [];
  return devices.value.filter((d) => d.farmId === selectedParcel.value.farmId);
});
const selectedDeviceOnline = computed(() => selectedDevices.value.filter((d) => d.status === 1).length);

/** 卡片上每块地的设备与告警计数 */
function parcelDevices(p) {
  return devices.value.filter((d) => d.farmId === p.farmId);
}
function parcelDeviceOnline(p) {
  return parcelDevices(p).filter((d) => d.status === 1).length;
}
function parcelAlerts(p) {
  return records.value.filter((r) => r.farmId === p.farmId && r.status === 0).length;
}
const recentAlerts = computed(() => [...records.value].sort((a, b) => Number(b.id) - Number(a.id)).slice(0, 5));

const METRIC_META = {
  温度: { min: 0, max: 50, optMin: 18, optMax: 32, icon: 'thermometer' },
  湿度: { min: 0, max: 100, optMin: 55, optMax: 85, icon: 'drop' },
  土壤湿度: { min: 0, max: 100, optMin: 38, optMax: 65, icon: 'drop' },
  光照: { min: 0, max: 60000, optMin: 15000, optMax: 50000, icon: 'sun' },
  CO2: { min: 250, max: 1500, optMin: 400, optMax: 800, icon: 'wind' },
  土壤pH: { min: 4, max: 9, optMin: 5.8, optMax: 7.0, icon: 'flask' }
};

function metricMeta(name) {
  return METRIC_META[name] || { min: 0, max: 100, optMin: 20, optMax: 80, icon: 'activity' };
}
function metricStage(m) {
  const meta = metricMeta(m.metric);
  const v = Number(m.value);
  if (v < meta.optMin || v > meta.optMax) return 'warn';
  return 'complete';
}
function metricRatio(m) {
  const meta = metricMeta(m.metric);
  return ratioInRange(m.value, meta.min, meta.max);
}
function metricIcon(m) {
  return metricMeta(m.metric).icon;
}

function deviceStats(farmId) {
  const list = devices.value.filter((d) => d.farmId === farmId);
  return { total: list.length, online: list.filter((d) => d.status === 1).length };
}
function scoreOf(parcelId) {
  return latestAssessments.value.find((a) => Number(a.parcelId) === Number(parcelId));
}

const traceSteps = computed(() => {
  const p = selectedParcel.value;
  const a = selectedAssess.value;
  const envOk = envMetrics.value.length > 0;
  return [
    { label: '资源台账', service: 'agri-resource', icon: 'layers', status: p ? 'done' : 'pending', hint: '查看地块资源基线' },
    { label: '环境感知', service: 'agri-device', icon: 'data', status: envOk ? 'done' : 'pending', hint: '查看环境分析' },
    {
      label: '适宜性评估',
      service: 'agri-suitability',
      icon: 'spark',
      status: a ? (a.riskLevel === 'HIGH' ? 'warn' : 'done') : 'pending',
      hint: '查看适宜性研判'
    },
    {
      label: '阈值告警',
      service: 'agri-alert',
      icon: 'alert',
      status: selectedAlerts.value.some((r) => r.status === 0) ? 'active' : selectedAlerts.value.length ? 'done' : 'pending',
      hint: '前往告警看板'
    }
  ];
});

async function loadCore() {
  const [f, d, r, s, p, a] = await Promise.all([
    api.listFarms(),
    api.listDevices(),
    api.listRecords(),
    api.marketSummary(),
    api.listParcels({ page: 1, size: 50 }),
    api.listAssessments({ page: 1, size: 50 })
  ]);
  farms.value = f || [];
  devices.value = d || [];
  records.value = r || [];
  summary.value = s || {};
  parcels.value = p?.records || [];
  assessments.value = a?.records || [];
  lastUpdated.value = fmtDate(new Date().toISOString());
  if (!selectedParcelId.value && parcels.value.length) selectedParcelId.value = parcels.value[0].id;
  if (selectedParcelId.value && !parcels.value.some((x) => String(x.id) === String(selectedParcelId.value))) {
    selectedParcelId.value = parcels.value[0]?.id ?? null;
  }
}

async function loadInitial() {
  loading.value = true;
  try {
    await loadCore();
  } catch (e) {
    toast('数据总览加载失败：' + e.message, 'error');
  } finally {
    loading.value = false;
  }
}

async function syncAll() {
  if (syncing.value) return;
  syncing.value = true;
  try {
    await trackTask(
      {
        title: '全域数据同步',
        subtitle: '资源 · 设备 · 告警 · 经营概览',
        service: 'agri-gateway',
        kind: 'sync',
        route: '/overview',
        steps: ['agri-gateway · 路由编排', 'agri-resource · 地块与适宜性拉取', 'agri-device + agri-alert · 设备与告警核验', 'agri-market · 经营概览汇总'],
        completeMessage: '全域数据已同步'
      },
      async ({ update }) => {
        update(24);
        const [d, r, s] = await Promise.all([api.listDevices(), api.listRecords(), api.marketSummary()]);
        update(58);
        const [p, a] = await Promise.all([api.listParcels({ page: 1, size: 50 }), api.listAssessments({ page: 1, size: 50 })]);
        update(88);
        devices.value = d || [];
        records.value = r || [];
        summary.value = s || {};
        parcels.value = p?.records || [];
        assessments.value = a?.records || [];
        lastUpdated.value = fmtDate(new Date().toISOString());
      }
    );
    toast('全域数据已同步至最新版本', 'success');
  } catch (e) {
    toast('同步失败：' + e.message, 'error');
  } finally {
    syncing.value = false;
  }
}

async function loadEnv(farmId) {
  if (!farmId) {
    envMetrics.value = [];
    return;
  }
  try {
    const list = await api.latestData(farmId);
    if (selectedParcel.value?.farmId !== farmId) return;
    const order = ['温度', '湿度', '土壤湿度', '光照', 'CO2', '土壤pH'];
    envMetrics.value = (list || []).sort((a, b) => {
      const ia = order.indexOf(a.metric);
      const ib = order.indexOf(b.metric);
      return (ia < 0 ? 99 : ia) - (ib < 0 ? 99 : ib);
    });
  } catch (e) {
    envMetrics.value = [];
  }
}

watch(
  () => selectedParcel.value?.farmId,
  (fid) => loadEnv(fid),
  { immediate: true }
);

function selectParcel(id) {
  selectedParcelId.value = id;
}

function assessmentOf(p) {
  return assessments.value.find((a) => Number(a.parcelId) === Number(p.id)) || null;
}

function goResource() {
  router.push('/resource');
}

function goResourceParcel(p, e) {
  const moved = morphGo(
    { path: '/resource', query: { parcel: p.id } },
    {
      el: e?.currentTarget || null,
      key: `parcel-${p.id}`,
      title: p.name,
      meta: `${p.cropType || '未定作物'} · ${fmtNum(p.area)} 亩`,
      tone: 'green',
      icon: 'layers'
    }
  );
  if (!moved) router.push({ path: '/resource', query: { parcel: p.id } });
}

function goSuitability(e) {
  if (!selectedParcel.value) return;
  const moved = morphGo(
    { path: '/suitability', query: { parcel: selectedParcel.value.id } },
    {
      el: e?.currentTarget || null,
      key: `parcel-${selectedParcel.value.id}`,
      title: selectedParcel.value.name,
      meta: `${selectedParcel.value.cropType || '未定作物'} · 适宜性评估`,
      tone: 'green',
      icon: 'spark'
    }
  );
  if (!moved) router.push({ path: '/suitability', query: { parcel: selectedParcel.value.id } });
}

function onTraceSelect(step, i) {
  const p = selectedParcel.value;
  const query = p ? { parcel: p.id } : {};
  if (i === 0) router.push({ path: '/resource', query });
  else if (i === 1) router.push({ path: '/data', query: p ? { farmId: p.farmId } : {} });
  else if (i === 2) router.push({ path: '/suitability', query });
  else router.push('/alert');
}

onMounted(loadInitial);
</script>

<template>
  <section class="view overview-view">
    <PageHead
      eyebrow="FARM DIGITAL TWIN · UNIFIED OPERATIONS"
      title="农场数字孪生总览"
      service="agri-gateway"
      icon="overview"
    >
      <template #meta>
        <span class="meta-chip"><i class="live-dot"></i>数据更新 {{ lastUpdated || '—' }}</span>
        <span class="meta-chip"><Icon name="layers" :size="13" />{{ parcels.length }} 个地块 · {{ fmtNum(totalArea, 1) }} 亩</span>
        <span class="meta-chip"><Icon name="market" :size="13" />在售 {{ summary.productCount ?? '—' }} 品 · 订单 {{ summary.orderCount ?? '—' }} 单</span>
      </template>
      <template #actions>
        <button type="button" class="btn ghost" @click="goResource">
          <Icon name="layers" :size="15" /> 资源台账
        </button>
        <button type="button" class="btn primary" :disabled="syncing" @click="syncAll">
          <Icon name="refresh" :size="15" :anim="syncing ? '' : 'pulse'" :active="syncing" /> {{ syncing ? '同步中…' : '同步全域数据' }}
        </button>
      </template>
    </PageHead>

    <div class="cards cards-5">
      <StatCard
        label="地块总数"
        icon="farm"
        :value="parcels.length || '-'"
        unit="块"
        :sub="`覆盖 ${farms.length} 个农场 · ${fmtNum(totalArea, 1)} 亩`"
        :delay="0"
      />
      <StatCard
        label="设备在线率"
        icon="device"
        tone="blue"
        :value="`${onlineCount} / ${devices.length}`"
        :progress="onlinePct"
        :stage="onlinePct >= 70 ? 'complete' : 'warn'"
        :sub="`在线率 ${onlinePct}% · ${devices.length - onlineCount} 台离线`"
        :delay="60"
      />
      <StatCard
        label="未处理告警"
        icon="alert"
        tone="amber"
        :value="unhandled"
        unit="条"
        :progress="unhandledPct"
        :stage="unhandled ? 'warn' : 'complete'"
        :sub="`累计 ${records.length} 条 · 待闭环 ${unhandled} 条`"
        :delay="120"
      />
      <StatCard
        label="平均适宜性"
        icon="spark"
        tone="green"
        :value="avgScore ? fmtNum(avgScore, 1) : '-'"
        unit="分"
        :progress="Math.min(100, avgScore)"
        :stage="avgScore >= 85 ? 'complete' : avgScore >= 70 ? 'warn' : 'idle'"
        :sub="`已评估 ${latestAssessments.length} / ${parcels.length} 个地块`"
        :delay="180"
      />
      <StatCard
        label="累计销售额"
        icon="money"
        tone="rose"
        :value="summary.salesAmount != null ? Number(summary.salesAmount).toFixed(2) : '-'"
        unit="元"
        :sub="`累计订单 ${summary.orderCount ?? 0} 单`"
        :delay="240"
      />
    </div>

    <div class="overview-grid">
      <div class="panel map-panel" v-spring-reveal="{ delay: 80, y: 18 }">
        <div class="panel-head">
          <div>
            <h3>地块态势</h3>
          </div>
          <span class="panel-chip">{{ parcels.length }} 块</span>
        </div>
        <div class="parcel-rail" :class="{ 'is-loading': loading }">
          <button
            v-for="(p, i) in parcels"
            :key="p.id"
            type="button"
            class="parcel-pill"
            :class="{ on: String(p.id) === String(selectedParcelId) }"
            v-spring-reveal="{ delay: i * 35, y: 10 }"
            @click="selectParcel(p.id)"
          >
            <div class="pr-top">
              <b>{{ p.name }}</b>
              <em v-if="assessmentOf(p)" :class="riskStage(assessmentOf(p).riskLevel)">
                {{ fmtNum(assessmentOf(p).totalScore, 1) }}
              </em>
            </div>
            <div class="pr-meta">{{ p.cropType || '未定作物' }} · {{ farmTypeText[p.farmType] || '其他' }} · {{ fmtNum(p.area, 1) }} 亩</div>
            <div class="pr-addr"><Icon name="map-pin" :size="11" />{{ p.address || '未登记位置' }}</div>
            <div class="pr-foot"><span>{{ p.parcelNo }}</span><span>v{{ p.version ?? 1 }}</span></div>
            <div class="pr-stats">
              <span>设备 {{ parcelDeviceOnline(p) }}/{{ parcelDevices(p).length }} 在线</span>
              <span :class="{ hot: parcelAlerts(p) > 0 }">告警 {{ parcelAlerts(p) }}</span>
            </div>
          </button>
        </div>
      </div>

      <aside
        class="panel insight-panel"
        v-morph-target="'parcel-' + (selectedParcel ? selectedParcel.id : '')"
      >
        <template v-if="selectedParcel">
          <div class="snap-head">
            <div class="snap-title">
              <span class="snap-eyebrow">SELECTED PARCEL · {{ selectedParcel.parcelNo }}</span>
              <h3>{{ selectedParcel.name }}</h3>
              <p><Icon name="map-pin" :size="13" />{{ selectedParcel.address || '暂无地址信息' }}</p>
            </div>
            <ScoreRing
              :score="selectedAssess ? Number(selectedAssess.totalScore) : 0"
              :size="112"
              :stroke="9"
              :stage="selectedAssess ? '' : 'idle'"
              label="适宜性"
              :decimals="1"
            />
          </div>

          <div class="snap-tags">
            <span class="tag"><i class="tag-dot"></i>{{ selectedParcel.cropType || '未定作物' }}</span>
            <span class="tag gray">{{ farmTypeText[selectedParcel.farmType] || '其他' }}</span>
            <span class="tag gray">{{ selectedParcel.soilType || '未登记土壤' }}</span>
            <span class="tag gray">{{ selectedParcel.irrigationType || '常规灌溉' }}</span>
            <span class="tag gray">v{{ selectedParcel.version ?? 1 }}</span>
          </div>

          <div class="snap-actions top">
            <button type="button" class="btn ghost sm" @click="goResourceParcel(selectedParcel, $event)">
              <Icon name="layers" :size="14" /> 资源台账
            </button>
            <button type="button" class="btn primary sm" @click="goSuitability($event)">
              <Icon name="spark" :size="14" /> {{ selectedAssess ? '查看评估' : '发起适宜性评估' }}
              <Icon name="arrow-right" :size="13" />
            </button>
          </div>

          <div class="snap-section-head">
            <span>环境快照</span>
            <em>{{ selectedDeviceOnline }}/{{ selectedDevices.length }} 台设备在线</em>
          </div>
          <div v-if="envMetrics.length" class="snap-metrics">
            <div v-for="m in envMetrics.slice(0, 4)" :key="m.metric" class="metric-tile" :class="{ warn: metricStage(m) === 'warn' }">
              <div class="mt-top">
                <span><Icon :name="metricIcon(m)" :size="13" />{{ m.metric }}</span>
                <i v-if="metricStage(m) === 'warn'" class="mt-warn">偏离最优</i>
              </div>
              <b>{{ Number(m.value).toFixed(Number(m.value) >= 1000 ? 0 : 1) }}<small>{{ m.unit }}</small></b>
              <VariableProgress :value="metricRatio(m)" :stage="metricStage(m)" :segments="12" :height="5" />
            </div>
          </div>
          <div v-else class="empty-inline">暂无该农场实时环境数据</div>

          <div v-if="selectedAssess" class="snap-risk">
            <div class="snap-risk-head">
              <span><Icon name="shield" :size="14" /> 适宜性研判</span>
              <StatusTag type="risk" :value="selectedAssess.riskLevel" />
            </div>
            <p>{{ selectedAssess.advice }}</p>
            <div class="snap-risk-meta">
              <span>主评作物 <b>{{ selectedAssess.primaryCrop }}</b></span>
              <span>推荐 <b>{{ selectedAssess.recommendedCrop }}</b></span>
              <span>数据版本 <b>{{ shortHash(selectedAssess.resourceDataVersion, 10) }}</b></span>
            </div>
          </div>
          <div v-else class="snap-risk muted">
            <div class="snap-risk-head"><span><Icon name="spark" :size="14" /> 尚未评估</span></div>
            <p>该地块还没有适宜性评估结果，点击「发起适宜性评估」将自动聚合 agri-resource 基线并计算。</p>
          </div>

          <div class="snap-trace">
            <TraceRail :steps="traceSteps" compact @select="onTraceSelect" />
          </div>
        </template>
        <div v-else class="empty-state">
          <Icon name="layers" :size="26" />
          <p>请在地图上选择一个地块</p>
        </div>
      </aside>
    </div>

    <div class="ov-lower">
      <div class="panel chain-panel" v-spring-reveal="{ delay: 100, y: 18 }">
        <div class="panel-head">
          <div>
            <h3>跨微服务数据链路</h3>
            <p>从地块资源到评估回写的同源追踪，点击节点可直接下钻对应服务。</p>
          </div>
          <span class="panel-chip">TRACE · 同源追踪</span>
        </div>
        <TraceRail :steps="traceSteps" @select="onTraceSelect" />
        <div class="chain-stats">
          <div class="chain-stat">
            <span>资源基线</span>
            <b>{{ parcels.length }} <small>地块</small></b>
            <em>agri-resource</em>
          </div>
          <div class="chain-stat">
            <span>评估覆盖</span>
            <b>{{ latestAssessments.length }} <small>份</small></b>
            <em>agri-suitability</em>
          </div>
          <div class="chain-stat">
            <span>在线设备</span>
            <b>{{ onlineCount }} <small>台</small></b>
            <em>agri-device</em>
          </div>
          <div class="chain-stat">
            <span>告警闭环</span>
            <b>{{ records.length - unhandled }} <small>条</small></b>
            <em>agri-alert</em>
          </div>
        </div>
      </div>

      <div class="panel ledger-panel" v-spring-reveal="{ delay: 150, y: 18 }">
        <div class="panel-head">
          <div>
            <h3>各地块概况</h3>
            <p>点击任意一行，将以同源 Morph 转场进入资源台账。</p>
          </div>
          <button type="button" class="link-btn" @click="goResource">全部台账 <Icon name="arrow-right" :size="12" /></button>
        </div>
        <div class="table-wrap">
          <table>
            <thead>
              <tr><th>地块</th><th>作物</th><th>面积(亩)</th><th>设备</th><th>适宜性</th><th></th></tr>
            </thead>
            <tbody>
              <tr
                v-for="f in parcels"
                :key="f.id"
                class="row-link"
                :class="{ 'is-current': String(f.id) === String(selectedParcelId) }"
                tabindex="0"
                @click="goResourceParcel(f, $event)"
                @keydown.enter="goResourceParcel(f, $event)"
              >
                <td>
                  <span class="cell-strong"><i class="cell-dot"></i>{{ f.name }}</span>
                </td>
                <td>{{ f.cropType || '-' }}</td>
                <td class="num">{{ fmtNum(f.area) }}</td>
                <td class="num">{{ deviceStats(f.farmId).online }} / {{ deviceStats(f.farmId).total }}</td>
                <td>
                  <span v-if="scoreOf(f.id)" class="score-inline" :class="riskStage(scoreOf(f.id).riskLevel)">
                    {{ fmtNum(scoreOf(f.id).totalScore, 1) }} <small>分</small>
                  </span>
                  <span v-else class="muted-text">未评估</span>
                </td>
                <td class="cell-arrow"><Icon name="arrow-up-right" :size="14" /></td>
              </tr>
              <tr v-if="!parcels.length"><td colspan="6" class="empty">暂无地块</td></tr>
            </tbody>
          </table>
        </div>
      </div>

      <div class="panel alert-mini-panel" v-spring-reveal="{ delay: 190, y: 18 }">
        <div class="panel-head">
          <div>
            <h3>最近告警</h3>
            <p>与 agri-alert 实时联动。</p>
          </div>
          <router-link to="/alert" class="link-btn">告警看板 <Icon name="arrow-right" :size="12" /></router-link>
        </div>
        <ul class="alert-mini-list">
          <li v-for="r in recentAlerts" :key="r.id" :class="{ unhandled: r.status === 0 }">
            <span class="alert-level" :class="`lv-${r.level}`"><i></i>{{ ['', '提示', '警告', '严重'][r.level] || '提示' }}</span>
            <div class="alert-mini-body">
              <b>{{ r.content }}</b>
              <small>{{ fmtDate(r.createTime) }} · {{ farms.find((f) => f.id === r.farmId)?.name || '地块 ' + r.farmId }}</small>
            </div>
            <StatusTag type="status" :status="r.status" />
          </li>
          <li v-if="!recentAlerts.length" class="empty-inline">当前无告警记录</li>
        </ul>
      </div>
    </div>
  </section>
</template>
