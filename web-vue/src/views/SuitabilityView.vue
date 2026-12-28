<script setup>
import { computed, nextTick, onMounted, ref, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import PageHead from '../components/PageHead.vue';
import StatCard from '../components/StatCard.vue';
import ScoreRing from '../components/ScoreRing.vue';
import VariableProgress from '../components/VariableProgress.vue';
import SegmentedControl from '../components/SegmentedControl.vue';
import Pager from '../components/Pager.vue';
import TraceRail from '../components/TraceRail.vue';
import StatusTag from '../components/StatusTag.vue';
import Icon from '../components/Icon.vue';
import * as api from '../api';
import { useToast } from '../composables/useToast';
import { trackTask } from '../composables/useTasks';
import { useMorph } from '../motion/morph';
import {
  downloadText,
  fmtDate,
  fmtNum,
  gradeText,
  riskStage,
  riskText,
  shortHash,
  statusGradeTone,
  toCsv,
  triggerText,
  zoneText
} from '../utils/format';

const route = useRoute();
const router = useRouter();
const { toast } = useToast();
const { go: morphGo } = useMorph();

const parcels = ref([]);
const crops = ref([]);
const allAssessments = ref([]);
const overview = ref({});
const loading = ref(true);
const selectedParcelId = ref(null);
const pinnedAssessId = ref(null);
const assessCrop = ref('');
const assessRunning = ref(false);
const batchRunning = ref(false);
const detailRef = ref(null);
const riskFilter = ref('ALL');
const page = ref(1);
const pageSize = 4;

const riskFilterOptions = [
  { value: 'ALL', label: '全部' },
  { value: 'LOW', label: '低风险' },
  { value: 'MEDIUM', label: '中风险' },
  { value: 'HIGH', label: '高风险' }
];

const latestByParcel = computed(() => {
  const m = {};
  [...allAssessments.value]
    .sort((a, b) => Number(a.id || 0) - Number(b.id || 0))
    .forEach((a) => (m[a.parcelId] = a));
  return m;
});

const selectedParcel = computed(() => parcels.value.find((p) => String(p.id) === String(selectedParcelId.value)) || null);
const latestAssess = computed(() => latestByParcel.value[selectedParcelId.value] || null);
const activeAssess = computed(() => {
  if (pinnedAssessId.value) {
    const hit = allAssessments.value.find((a) => a.id === pinnedAssessId.value);
    if (hit) return hit;
  }
  return latestAssess.value;
});
const isPinned = computed(() => !!(pinnedAssessId.value && activeAssess.value && activeAssess.value.id === pinnedAssessId.value));

const highRiskCount = computed(() => Number(overview.value.riskDistribution?.HIGH || 0) + Number(overview.value.riskDistribution?.CRITICAL || 0));
const mediumRiskCount = computed(() => Number(overview.value.riskDistribution?.MEDIUM || 0));
const coveredPct = computed(() => (parcels.value.length ? Math.round((Number(overview.value.coveredParcels || 0) / parcels.value.length) * 100) : 0));
const avgScore = computed(() => Number(overview.value.avgScore || 0));

const activeCropProfile = computed(() => {
  return crops.value.find((c) => c.cropName === assessCrop.value) || crops.value[0] || null;
});

const filteredHistory = computed(() => {
  let list = [...allAssessments.value].sort((a, b) => Number(b.id) - Number(a.id));
  if (riskFilter.value === 'HIGH') list = list.filter((a) => a.riskLevel === 'HIGH' || a.riskLevel === 'CRITICAL');
  else if (riskFilter.value !== 'ALL') list = list.filter((a) => a.riskLevel === riskFilter.value);
  return list;
});
const pages = computed(() => Math.max(1, Math.ceil(filteredHistory.value.length / pageSize)));
const pagedHistory = computed(() => {
  const p = Math.min(page.value, pages.value);
  return filteredHistory.value.slice((p - 1) * pageSize, p * pageSize);
});

const traceSteps = computed(() => {
  const a = activeAssess.value;
  return [
    { label: '资源基线', service: 'agri-resource', icon: 'layers', status: a ? 'done' : 'pending', hint: '查看地块资源基线', clickable: true },
    { label: '维度评分', service: 'agri-suitability', icon: 'gauge', status: a ? 'done' : 'pending', hint: '七维度加权得分' },
    {
      label: '风险预警',
      service: 'suitability-engine',
      icon: 'warning',
      status: a ? (a.riskCount ? 'warn' : 'done') : 'pending',
      hint: a ? `${a.riskCount || 0} 项风险提示` : '等待评估'
    },
    { label: '回写台账', service: 'agri-resource', icon: 'history', status: a ? 'done' : 'pending', hint: a?.snapshotId ? `快照 #${a.snapshotId} 已绑定` : '等待回写' }
  ];
});

const dimensionStage = (d) => {
  if (d.status === 'OPTIMAL') return 'complete';
  if (d.status === 'SUBOPTIMAL') return 'running';
  if (d.status === 'OUT_OF_RANGE') return 'error';
  return 'idle';
};
const dimensionLabel = (d) => ({ OPTIMAL: '最优', SUBOPTIMAL: '次优', OUT_OF_RANGE: '越界', NO_DATA: '无数据' }[d.status] || d.status || '—');
const scoreStage = (s) => (s >= 85 ? 'complete' : s >= 70 ? 'warn' : 'error');
const rankStage = (s) => (s >= 85 ? 'complete' : s >= 70 ? 'running' : 'warn');

const CROP_FIELDS = [
  { label: '温度', unit: '℃', min: 'tempOptMin', max: 'tempOptMax', icon: 'thermometer' },
  { label: '空气湿度', unit: '%', min: 'humidityOptMin', max: 'humidityOptMax', icon: 'drop' },
  { label: '土壤湿度', unit: '%', min: 'soilMoistureOptMin', max: 'soilMoistureOptMax', icon: 'drop' },
  { label: '光照', unit: 'lux', min: 'lightOptMin', max: 'lightOptMax', icon: 'sun' },
  { label: '土壤 pH', unit: '', min: 'phOptMin', max: 'phOptMax', icon: 'flask' },
  { label: 'CO₂', unit: 'ppm', min: 'co2OptMin', max: 'co2OptMax', icon: 'wind' },
  { label: '有机质', unit: '%', min: 'omOptMin', max: 'omOptMax', icon: 'leaf' }
];

async function loadAll(showLoading = true) {
  if (showLoading) loading.value = true;
  try {
    const [p, c, o, a] = await Promise.all([
      api.listParcels({ page: 1, size: 50 }),
      api.listCrops(),
      api.getSuitabilityOverview(),
      api.listAssessments({ page: 1, size: 100 })
    ]);
    parcels.value = p?.records || [];
    crops.value = c || [];
    overview.value = o || {};
    allAssessments.value = a?.records || [];
    if (!selectedParcelId.value && parcels.value.length) {
      selectedParcelId.value = parcels.value[0].id;
    }
    if (selectedParcelId.value && !parcels.value.some((x) => String(x.id) === String(selectedParcelId.value))) {
      selectedParcelId.value = parcels.value[0]?.id ?? null;
    }
    syncCropDefault();
  } catch (e) {
    toast('适宜性数据加载失败：' + e.message, 'error');
  } finally {
    if (showLoading) loading.value = false;
  }
}

async function reloadAssessmentsOnly() {
  const [o, a] = await Promise.all([api.getSuitabilityOverview(), api.listAssessments({ page: 1, size: 100 })]);
  overview.value = o || {};
  allAssessments.value = a?.records || [];
}

function syncCropDefault() {
  const p = selectedParcel.value;
  if (!p) return;
  const names = crops.value.map((c) => c.cropName);
  assessCrop.value = names.includes(p.cropType) ? p.cropType : crops.value[0]?.cropName || p.cropType || '';
}

function selectParcel(id, { fromMap = false } = {}) {
  selectedParcelId.value = id;
  pinnedAssessId.value = null;
  syncCropDefault();
  router.replace({ query: { ...route.query, parcel: String(id) } }).catch(() => {});
  if (fromMap) {
    nextTick(() => detailRef.value?.scrollIntoView({ block: 'nearest' }));
  }
}

function selectHistory(a) {
  selectedParcelId.value = a.parcelId;
  pinnedAssessId.value = a.id;
  syncCropDefault();
  router.replace({ query: { ...route.query, parcel: String(a.parcelId) } }).catch(() => {});
  nextTick(() => detailRef.value?.scrollIntoView({ block: 'nearest' }));
}

function viewLatest() {
  pinnedAssessId.value = null;
}

async function runAssess(parcelArg) {
  const p = parcelArg || selectedParcel.value;
  if (!p || assessRunning.value) return;
  if (String(p.id) !== String(selectedParcelId.value)) {
    selectedParcelId.value = p.id;
    pinnedAssessId.value = null;
    syncCropDefault();
    router.replace({ query: { ...route.query, parcel: String(p.id) } }).catch(() => {});
  }
  const crop = String(p.id) === String(selectedParcelId.value) ? assessCrop.value || p.cropType : p.cropType;
  assessRunning.value = true;
  try {
    const res = await trackTask(
      {
        title: `适宜性评估 · ${p.name}`,
        subtitle: `${crop || '当前作物'} · 七维度加权评分`,
        service: 'agri-suitability',
        kind: 'assessment',
        route: '/suitability',
        query: { parcel: String(p.id) },
        steps: ['agri-resource · 聚合资源基线', 'agri-suitability · 七维度评分与区划研判', 'agri-resource · 回写适宜性绑定'],
        tone: (r) => (r?.riskLevel === 'HIGH' || r?.riskLevel === 'CRITICAL' ? 'warn' : 'success'),
        completeMessage: (r) => `综合得分 ${fmtNum(r?.totalScore, 1)} · ${gradeText[r?.grade] || ''}`
      },
      async ({ update }) => {
        update(26);
        const r = await api.assessParcel({
          parcelId: p.id,
          cropName: crop || undefined,
          force: true,
          idempotencyKey: `ui-assess-${p.id}-${Date.now()}`
        });
        update(74);
        await reloadAssessmentsOnly();
        update(92);
        return r;
      }
    );
    pinnedAssessId.value = null;
    const kind = res?.riskLevel === 'HIGH' || res?.riskLevel === 'CRITICAL' ? 'warn' : 'success';
    toast(
      `「${p.name}」评估完成：${fmtNum(res?.totalScore, 1)} 分 · ${gradeText[res?.grade] || res?.grade}${res?.riskCount ? ` · ${res.riskCount} 项风险` : ''}`,
      kind
    );
  } catch (e) {
    toast('评估失败：' + e.message, 'error');
  } finally {
    assessRunning.value = false;
  }
}

async function runBatch() {
  if (batchRunning.value || !parcels.value.length) return;
  batchRunning.value = true;
  try {
    const results = await trackTask(
      {
        title: '全地块批量评估',
        subtitle: `${parcels.value.length} 个地块 · 按当前作物逐块研判`,
        service: 'agri-suitability',
        kind: 'assessment',
        route: '/suitability',
        steps: ['agri-resource · 批量固化各地块基线', 'agri-suitability · 逐地块维度评分', 'agri-resource · 批量回写适宜性绑定'],
        tone: (list) => (Array.isArray(list) && list.some((r) => r.riskLevel === 'HIGH' || r.riskLevel === 'CRITICAL') ? 'warn' : 'success'),
        completeMessage: (list) => `${Array.isArray(list) ? list.length : 0} 个地块评估完成`
      },
      async ({ update }) => {
        update(24);
        const list = await api.assessBatch({ parcelIds: parcels.value.map((p) => p.id), force: true });
        update(78);
        await reloadAssessmentsOnly();
        update(94);
        return list || [];
      }
    );
    pinnedAssessId.value = null;
    const risk = (results || []).filter((r) => r.riskLevel === 'HIGH' || r.riskLevel === 'CRITICAL').length;
    toast(`批量评估完成：${(results || []).length} 个地块${risk ? `，其中 ${risk} 个高风险` : '，全部在可控范围'}`, risk ? 'warn' : 'success');
  } catch (e) {
    toast('批量评估失败：' + e.message, 'error');
  } finally {
    batchRunning.value = false;
  }
}

async function exportReport() {
  if (!allAssessments.value.length) {
    toast('暂无可导出的评估记录', 'warn');
    return;
  }
  try {
    await trackTask(
      {
        title: '适宜性评估报表导出',
        subtitle: `${allAssessments.value.length} 条评估记录 · CSV`,
        service: 'agri-suitability',
        kind: 'report',
        route: '/suitability',
        steps: ['agri-suitability · 汇总评估结果与风险项', '本地 · 生成标准 CSV 报表', '浏览器 · 触发文件下载'],
        completeMessage: '评估报表已导出'
      },
      async ({ update }) => {
        update(38);
        await new Promise((r) => setTimeout(r, 420));
        const rows = [
          ['评估编号', '地块ID', '地块名称', '主评作物', '综合得分', '等级', '风险等级', '风险数', '推荐作物', '区划类型', '触发方式', '数据版本', '快照ID', '评估时间'],
          ...allAssessments.value.map((a) => [
            a.assessmentNo,
            a.parcelId,
            a.parcelName,
            a.primaryCrop,
            fmtNum(a.totalScore, 2),
            gradeText[a.grade] || a.grade,
            riskText[a.riskLevel] || a.riskLevel,
            a.riskCount ?? 0,
            a.recommendedCrop,
            zoneText[a.zoneType] || a.zoneType,
            triggerText[a.triggerType] || a.triggerType,
            a.resourceDataVersion || '',
            a.snapshotId ?? '',
            fmtDate(a.createTime)
          ])
        ];
        update(82);
        const stamp = new Date().toISOString().slice(0, 10).replace(/-/g, '');
        downloadText(`suitability-report-${stamp}.csv`, toCsv(rows));
        update(96);
      }
    );
    toast('适宜性评估报表已开始下载', 'success');
  } catch (e) {
    toast('导出失败：' + e.message, 'error');
  }
}

function handleTrace(step, i) {
  const p = selectedParcel.value;
  if (!p) return;
  if (i === 0) {
    const moved = morphGo(
      { path: '/resource', query: { parcel: String(p.id) } },
      {
        el: detailRef.value,
        key: `parcel-${p.id}`,
        title: p.name,
        meta: `资源基线 · ${p.cropType || '未定作物'}`,
        tone: 'green',
        icon: 'layers'
      }
    );
    if (!moved) router.push({ path: '/resource', query: { parcel: String(p.id) } });
  } else if (i === 2) {
    router.push('/alert');
  }
}

function goData() {
  if (!selectedParcel.value) return;
  router.push({ path: '/data', query: { farmId: selectedParcel.value.farmId } });
}

watch(riskFilter, () => {
  page.value = 1;
});
watch(pages, (np) => {
  if (page.value > np) page.value = np;
});
watch(page, () => {
  // 翻页后历史列表顶部重新进入视口，避免停在列表底部
  nextTick(() => document.querySelector('.history-panel')?.scrollIntoView({ block: 'nearest' }));
});

watch(
  () => route.query.parcel,
  (val) => {
    if (!val) return;
    if (String(val) !== String(selectedParcelId.value)) {
      selectedParcelId.value = /^\d+$/.test(String(val)) ? Number(val) : val;
      pinnedAssessId.value = null;
      syncCropDefault();
    }
  }
);

onMounted(async () => {
  if (route.query.parcel) {
    selectedParcelId.value = /^\d+$/.test(String(route.query.parcel)) ? Number(route.query.parcel) : route.query.parcel;
  }
  await loadAll();
});
</script>

<template>
  <section class="view suitability-view">
    <PageHead
      eyebrow="CROP SUITABILITY ENGINE · ASSESSMENT WORKSPACE"
      title="作物适宜性评估"
      desc="agri-suitability 拉取资源基线，按温度、湿度、土壤、光照、pH、CO₂ 与有机质七维度加权评分，输出种植区划、风险预警并回写资源台账。"
      service="agri-suitability"
      icon="spark"
    >
      <template #meta>
        <span class="meta-chip"><i class="live-dot"></i>累计 {{ overview.totalAssessments ?? allAssessments.length }} 次评估</span>
        <span class="meta-chip"><Icon name="farm" :size="13" />覆盖 {{ overview.coveredParcels ?? 0 }} 个地块</span>
        <span class="meta-chip"><Icon name="spark" :size="13" />七维度加权 · 幂等评估</span>
      </template>
      <template #actions>
        <button type="button" class="btn ghost" @click="exportReport">
          <Icon name="download" :size="15" /> 导出报告
        </button>
        <button type="button" class="btn primary" :disabled="batchRunning" @click="runBatch">
          <Icon name="zap" :size="15" :anim="batchRunning ? '' : 'pulse'" :active="batchRunning" />
          {{ batchRunning ? '批量评估中…' : '批量评估全部地块' }}
        </button>
      </template>
    </PageHead>

    <div class="cards cards-4">
      <StatCard label="累计评估" icon="gauge" :value="overview.totalAssessments ?? allAssessments.length" unit="次" :sub="`手动 / 批量 / 事件驱动多源触发`" :delay="0" />
      <StatCard label="覆盖地块" icon="farm" tone="blue" :value="overview.coveredParcels ?? 0" unit="块" :progress="coveredPct" stage="complete" :sub="`覆盖率 ${coveredPct}% · 共 ${parcels.length} 个地块`" :delay="50" />
      <StatCard label="平均适宜性得分" icon="spark" :value="fmtNum(avgScore, 1)" unit="分" :progress="avgScore" :stage="scoreStage(avgScore)" :sub="`优秀 ${overview.gradeDistribution?.EXCELLENT ?? 0} · 良好 ${overview.gradeDistribution?.GOOD ?? 0}`" :delay="100" />
      <StatCard label="待关注风险" icon="warning" tone="amber" :value="highRiskCount + mediumRiskCount" unit="项" :progress="Math.min(100, (highRiskCount + mediumRiskCount) * 12)" :stage="highRiskCount ? 'error' : mediumRiskCount ? 'warn' : 'complete'" :sub="`高风险 ${highRiskCount} · 中风险 ${mediumRiskCount}`" :delay="150" />
    </div>

    <div class="suit-grid">
      <div class="suit-left">
        <div class="panel" v-spring-reveal="{ delay: 60, y: 16 }">
          <div class="panel-head">
            <div>
              <h3>评估地块</h3>
              <p>按最新评估风险标记地块，点击切换评估对象。</p>
            </div>
            <span class="panel-chip">{{ parcels.length }} 块 · agri-suitability</span>
          </div>
          <div class="parcel-rail">
            <button
              v-for="p in parcels"
              :key="p.id"
              type="button"
              class="parcel-pill"
              :class="{ on: String(p.id) === String(selectedParcelId) }"
              @click="selectParcel(p.id)"
            >
              <div class="pr-top">
                <b>{{ p.name }}</b>
                <em v-if="allAssessments.find((a) => Number(a.parcelId) === Number(p.id))" :class="riskStage(allAssessments.find((a) => Number(a.parcelId) === Number(p.id)).riskLevel)">
                  {{ fmtNum(allAssessments.find((a) => Number(a.parcelId) === Number(p.id)).totalScore, 1) }}
                </em>
              </div>
              <div class="pr-meta">{{ p.cropType || '未定作物' }} · {{ fmtNum(p.area, 1) }} 亩</div>
              <div class="pr-foot"><span>{{ p.parcelNo }}</span><span>{{ p.soilType || '未登记土壤' }}</span></div>
            </button>
          </div>
        </div>

        <div
          ref="detailRef"
          class="panel assess-detail"
          v-morph-target="'parcel-' + (selectedParcel ? selectedParcel.id : '')"
        >
          <template v-if="selectedParcel">
            <div class="assess-head">
              <div class="assess-title">
                <span class="snap-eyebrow">ASSESSMENT TARGET · {{ selectedParcel.parcelNo }}</span>
                <h3>{{ selectedParcel.name }}</h3>
                <div class="snap-tags">
                  <span class="tag"><i class="tag-dot"></i>{{ selectedParcel.cropType || '未定作物' }}</span>
                  <span class="tag gray">{{ fmtNum(selectedParcel.area, 1) }} 亩</span>
                  <span class="tag gray">{{ selectedParcel.soilType || '未登记土壤' }}</span>
                </div>
              </div>
              <div class="assess-controls">
                <label class="crop-select">
                  <span>评估作物</span>
                  <select v-model="assessCrop" :disabled="assessRunning">
                    <option v-for="c in crops" :key="c.cropName" :value="c.cropName">{{ c.cropName }} · {{ c.category }}</option>
                    <option v-if="selectedParcel.cropType && !crops.some((c) => c.cropName === selectedParcel.cropType)" :value="selectedParcel.cropType">
                      {{ selectedParcel.cropType }}
                    </option>
                  </select>
                </label>
                <button type="button" class="btn primary sm" :disabled="assessRunning" @click="runAssess()">
                  <Icon name="spark" :size="14" :active="assessRunning" anim="pulse" />
                  {{ assessRunning ? '计算中…' : activeAssess ? '重新评估' : '发起评估' }}
                </button>
              </div>
            </div>

            <div v-if="isPinned" class="pinned-banner">
              <span><Icon name="history" :size="13" /> 正在查看历史记录 <b>{{ activeAssess.assessmentNo }}</b>（{{ fmtDate(activeAssess.createTime) }}）</span>
              <button type="button" class="link-btn" @click="viewLatest">回到最新评估</button>
            </div>

            <template v-if="activeAssess">
              <div class="score-hero">
                <ScoreRing
                  :score="Number(activeAssess.totalScore)"
                  :size="168"
                  :stroke="12"
                  label="综合适宜性"
                  :decimals="1"
                />
                <div class="score-info">
                  <div class="score-badges">
                    <span class="grade-badge" :class="`g-${activeAssess.grade}`">{{ gradeText[activeAssess.grade] || activeAssess.grade }}</span>
                    <StatusTag type="risk" :value="activeAssess.riskLevel" />
                    <span class="zone-badge">{{ zoneText[activeAssess.zoneType] || activeAssess.zoneType }}</span>
                    <span class="tag gray">{{ triggerText[activeAssess.triggerType] || activeAssess.triggerType }}</span>
                  </div>
                  <div class="score-kv">
                    <div><span>主评作物</span><b>{{ activeAssess.primaryCrop }}</b></div>
                    <div><span>推荐作物</span><b class="hl">{{ activeAssess.recommendedCrop }}</b></div>
                    <div><span>风险项</span><b :class="{ bad: activeAssess.riskCount }">{{ activeAssess.riskCount ?? 0 }} 项</b></div>
                    <div><span>评估版本</span><b>v{{ activeAssess.assessmentVersion ?? 1 }}</b></div>
                  </div>
                  <p class="advice-text"><Icon name="info" :size="14" />{{ activeAssess.advice }}</p>
                  <div class="score-meta">
                    <span>评估编号 <b>{{ activeAssess.assessmentNo }}</b></span>
                    <span>资源基线 <b>{{ shortHash(activeAssess.resourceDataVersion, 12) }}</b></span>
                    <span>快照 <b>#{{ activeAssess.snapshotId ?? '—' }}</b></span>
                    <span>时间 <b>{{ fmtDate(activeAssess.createTime) }}</b></span>
                  </div>
                </div>
              </div>

              <div class="trace-block">
                <TraceRail :steps="traceSteps" compact @select="handleTrace" />
              </div>

              <div class="assess-section-head">
                <span><Icon name="gauge" :size="14" /> 七维度加权得分</span>
                <em>加权总分 {{ fmtNum(activeAssess.totalScore, 2) }} 分</em>
              </div>
              <div class="dimension-grid">
                <div
                  v-for="(d, i) in activeAssess.dimensions || []"
                  :key="d.dimension"
                  class="dim-card"
                  :class="`is-${dimensionStage(d)}`"
                  v-spring-reveal="{ delay: i * 35, y: 10, scale: 0.99 }"
                >
                  <div class="dim-top">
                    <b>{{ d.label }}</b>
                    <span class="dim-status">{{ dimensionLabel(d) }}</span>
                  </div>
                  <div class="dim-value">
                    {{ fmtNum(d.indicatorValue, d.unit === 'lux' ? 0 : 1) }}<small>{{ d.unit }}</small>
                    <em>权重 {{ Math.round(Number(d.weight || 0) * 100) }}%</em>
                  </div>
                  <VariableProgress :value="Number(d.score)" :stage="dimensionStage(d)" :segments="16" :height="7" show-value :label="`得分 ${fmtNum(d.score, 1)}`" />
                  <p class="dim-tip">{{ d.suggestion }}</p>
                </div>
              </div>

              <div class="assess-two-col">
                <div class="risk-block">
                  <div class="assess-section-head">
                    <span><Icon name="warning" :size="14" /> 风险预警</span>
                    <em>{{ (activeAssess.risks || []).length }} 项</em>
                  </div>
                  <ul v-if="(activeAssess.risks || []).length" class="risk-list">
                    <li v-for="r in activeAssess.risks" :key="r.riskCode" :class="`lv-${r.level}`">
                      <div class="risk-head">
                        <StatusTag :type="'risk'" :value="r.level" />
                        <b>{{ r.metricName || r.riskType }}</b>
                        <span class="risk-val">{{ fmtNum(r.currentValue, 1) }}</span>
                      </div>
                      <p>{{ r.message }}</p>
                      <small><Icon name="spark" :size="12" />{{ r.suggestion }}</small>
                    </li>
                  </ul>
                  <div v-else class="all-clear">
                    <Icon name="circle-check" :size="20" anim="pulse" :active="true" />
                    <span>七维度均处于安全区间，未发现风险项。</span>
                  </div>
                </div>

                <div class="rank-block">
                  <div class="assess-section-head">
                    <span><Icon name="target" :size="14" /> 作物适宜性排名</span>
                    <em>{{ (activeAssess.ranking || []).length }} 种作物</em>
                  </div>
                  <div class="rank-list">
                    <div v-for="(c, i) in activeAssess.ranking || []" :key="c.cropCode" class="rank-item" :class="{ recommended: c.recommended }">
                      <div class="rank-row">
                        <span class="rank-no">{{ String(i + 1).padStart(2, '0') }}</span>
                        <b>{{ c.cropName }}</b>
                        <span v-if="c.recommended" class="rec-chip">推荐</span>
                        <em>{{ fmtNum(c.totalScore, 1) }} 分</em>
                      </div>
                      <VariableProgress :value="Number(c.totalScore)" :stage="rankStage(Number(c.totalScore))" :segments="18" :height="6" />
                    </div>
                  </div>
                </div>
              </div>
            </template>

            <div v-else class="empty-state assess-empty">
              <span class="empty-orb"><Icon name="spark" :size="26" anim="breathe" :active="true" /></span>
              <h4>该地块尚未开展适宜性评估</h4>
              <p>系统将自动拉取 agri-resource 的土壤、气象与环境基线，计算七维度得分、风险预警与作物排名。</p>
              <button type="button" class="btn primary" :disabled="assessRunning" @click="runAssess()">
                <Icon name="spark" :size="15" /> {{ assessRunning ? '正在计算…' : `评估 ${selectedParcel.cropType || assessCrop || '当前作物'}` }}
              </button>
            </div>
          </template>
          <div v-else class="empty-state">
            <Icon name="spark" :size="26" />
            <p>请选择地图上的地块开始适宜性评估。</p>
          </div>
        </div>
      </div>

      <aside class="suit-right">
        <div class="panel history-panel" v-spring-reveal="{ delay: 120, y: 16 }">
          <div class="panel-head">
            <div>
              <h3>评估记录</h3>
              <p>点击任意记录可回看当时的维度得分与风险明细。</p>
            </div>
          </div>
          <SegmentedControl v-model="riskFilter" :options="riskFilterOptions" size="sm" aria-label="风险等级筛选" />
          <div class="history-list">
            <button
              v-for="(a, i) in pagedHistory"
              :key="a.id"
              type="button"
              class="history-card"
              :class="{ active: activeAssess && activeAssess.id === a.id }"
              v-spring-reveal="{ delay: i * 40, y: 12, scale: 0.985 }"
              v-spring-hover="{ y: -2, scale: 1.008 }"
              @click="selectHistory(a)"
            >
              <div class="hc-top">
                <span class="hc-score" :class="`tone-${statusGradeTone(a.grade)}`">{{ fmtNum(a.totalScore, 1) }}</span>
                <div class="hc-title">
                  <b>{{ a.parcelName }}</b>
                  <small>{{ a.assessmentNo }} · {{ fmtDate(a.createTime) }}</small>
                </div>
                <span class="hc-risk-dot" :class="`risk-${a.riskLevel}`" :title="riskText[a.riskLevel]"></span>
              </div>
              <div class="hc-meta">
                <span>{{ gradeText[a.grade] || a.grade }}</span>
                <span>{{ a.primaryCrop }} → {{ a.recommendedCrop }}</span>
                <span v-if="a.riskCount">{{ a.riskCount }} 项风险</span>
                <span v-else>无风险</span>
              </div>
              <VariableProgress :value="Number(a.totalScore)" :stage="riskStage(a.riskLevel)" :segments="20" :height="4" />
            </button>
            <div v-if="!pagedHistory.length" class="empty-inline">当前筛选下暂无评估记录</div>
          </div>
          <div class="history-foot">
            <Pager :page="page" :pages="pages" :total="filteredHistory.length" @change="(p) => (page = p)" />
          </div>
        </div>

        <div class="panel crop-panel" v-spring-reveal="{ delay: 170, y: 16 }">
          <div class="panel-head">
            <div>
              <h3>作物参数知识库</h3>
              <p>agri-suitability 内置的适宜区间，用于维度评分与风险判定。</p>
            </div>
          </div>
          <div class="crop-pills">
            <button
              v-for="c in crops"
              :key="c.cropCode"
              type="button"
              class="crop-pill"
              :class="{ active: activeCropProfile && activeCropProfile.cropCode === c.cropCode }"
              @click="assessCrop = c.cropName"
            >
              <Icon name="leaf" :size="12" /> {{ c.cropName }}
            </button>
          </div>
          <template v-if="activeCropProfile">
            <p class="crop-desc">{{ activeCropProfile.description }}</p>
            <div class="crop-range-grid">
              <div v-for="f in CROP_FIELDS" :key="f.label" class="crop-range">
                <span><Icon :name="f.icon" :size="12" />{{ f.label }}</span>
                <b>{{ fmtNum(activeCropProfile[f.min], 1) }} ~ {{ fmtNum(activeCropProfile[f.max], 1) }}<small>{{ f.unit }}</small></b>
              </div>
            </div>
          </template>
        </div>
      </aside>
    </div>
  </section>
</template>
