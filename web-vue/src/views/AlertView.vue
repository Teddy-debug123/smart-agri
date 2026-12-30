<script setup>
import { computed, onMounted, ref } from 'vue';
import { useRouter } from 'vue-router';
import PageHead from '../components/PageHead.vue';
import StatCard from '../components/StatCard.vue';
import SegmentedControl from '../components/SegmentedControl.vue';
import StatusTag from '../components/StatusTag.vue';
import TraceRail from '../components/TraceRail.vue';
import DismissPanel from '../components/DismissPanel.vue';
import VariableProgress from '../components/VariableProgress.vue';
import Icon from '../components/Icon.vue';
import * as api from '../api';
import { auth } from '../store/auth';
import { useToast } from '../composables/useToast';
import { trackTask } from '../composables/useTasks';
import { useMorph } from '../motion/morph';
import { fmtDate, fmtNum, levelText, farmTypeText } from '../utils/format';

const router = useRouter();
const { toast } = useToast();
const { go: morphGo } = useMorph();

const farms = ref([]);
const rules = ref([]);
const records = ref([]);
const loading = ref(true);
const checking = ref(false);
const checkingAll = ref(false);
const statusFilter = ref('all');
const levelFilter = ref('all');
const categoryFilter = ref('all');
const selectedId = ref(null);
const drawerOpen = ref(false);

/** 告警类别：环境指标 / 设备故障 / 系统运行 */
const CATEGORY = {
  ENV: { label: '环境', icon: 'data' },
  DEVICE: { label: '设备', icon: 'device' },
  SYSTEM: { label: '系统', icon: 'shield' }
};
const categoryOptions = [
  { value: 'all', label: '全部类别' },
  { value: 'ENV', label: '环境' },
  { value: 'DEVICE', label: '设备' },
  { value: 'SYSTEM', label: '系统' }
];

const statusOptions = [
  { value: 'all', label: '全部' },
  { value: 'open', label: '未处理' },
  { value: 'done', label: '已处理' }
];
const levelOptions = [
  { value: 'all', label: '全部级别' },
  { value: '3', label: '严重' },
  { value: '2', label: '警告' },
  { value: '1', label: '提示' }
];

const unhandled = computed(() => records.value.filter((r) => r.status === 0).length);
const severe = computed(() => records.value.filter((r) => r.level === 3 && r.status === 0).length);
const handled = computed(() => records.value.filter((r) => r.status === 1).length);
const handledPct = computed(() => (records.value.length ? Math.round((handled.value / records.value.length) * 100) : 0));

/** 各类别未处理数量 */
function openCount(category) {
  return records.value.filter((r) => r.status === 0 && (category === 'all' || (r.category || 'ENV') === category)).length;
}
const envOpen = computed(() => openCount('ENV'));
const deviceOpen = computed(() => openCount('DEVICE'));
const systemOpen = computed(() => openCount('SYSTEM'));

const filtered = computed(() => {
  let list = [...records.value].sort((a, b) => {
    if (a.status !== b.status) return a.status - b.status;
    return Number(b.id) - Number(a.id);
  });
  if (statusFilter.value === 'open') list = list.filter((r) => r.status === 0);
  if (statusFilter.value === 'done') list = list.filter((r) => r.status === 1);
  if (levelFilter.value !== 'all') list = list.filter((r) => String(r.level) === levelFilter.value);
  if (categoryFilter.value !== 'all') list = list.filter((r) => (r.category || 'ENV') === categoryFilter.value);
  return list;
});

function categoryOf(r) {
  return CATEGORY[r?.category] || CATEGORY.ENV;
}

const selected = computed(() => records.value.find((r) => r.id === selectedId.value) || null);
const selectedRule = computed(() => {
  const r = selected.value;
  if (!r) return null;
  return rules.value.find((x) => x.id === r.ruleId) || rules.value.find((x) => x.farmId === r.farmId && x.metric === r.metric) || null;
});

const drawerSteps = computed(() => {
  const r = selected.value;
  if (!r) return [];
  return [
    { label: '环境感知', service: 'agri-device', icon: 'data', status: 'done', hint: '查看环境分析', clickable: true },
    { label: '阈值比对', service: 'agri-alert', icon: 'shield', status: 'done', hint: '命中阈值规则' },
    { label: '资源台账', service: 'agri-resource', icon: 'layers', status: 'done', hint: '查看地块资源基线', clickable: true },
    { label: '处理闭环', service: 'alert-workflow', icon: 'check', status: r.status === 1 ? 'done' : 'active', hint: r.status === 1 ? '已闭环' : '等待人工处理' }
  ];
});

function farmName(id) {
  return farms.value.find((f) => f.id === id)?.name || `地块/农场 #${id}`;
}
function ruleOf(r) {
  return rules.value.find((x) => x.id === r.ruleId);
}
function ruleZone(rule) {
  const min = Number(rule.minValue);
  const max = Number(rule.maxValue);
  const span = Math.max(max - min, 1);
  const lo = min - span * 0.5;
  const hi = max + span * 0.5;
  const left = ((min - lo) / (hi - lo)) * 100;
  const width = ((max - min) / (hi - lo)) * 100;
  return { left: `${left}%`, width: `${width}%` };
}

async function loadData(showLoading = true) {
  if (showLoading) loading.value = true;
  try {
    const [f, r, rec] = await Promise.all([api.listFarms(), api.listRules(), api.listRecords()]);
    farms.value = f || [];
    rules.value = r || [];
    records.value = rec || [];
    if (selectedId.value && !records.value.some((x) => x.id === selectedId.value)) {
      selectedId.value = null;
      drawerOpen.value = false;
    }
  } catch (e) {
    toast('告警数据加载失败：' + e.message, 'error');
  } finally {
    if (showLoading) loading.value = false;
  }
}

function openDetail(r) {
  selectedId.value = r.id;
  drawerOpen.value = true;
}

async function handle(record) {
  const r = record || selected.value;
  if (!r || r.status !== 0) return;
  try {
    await trackTask(
      {
        title: `处理告警 #${r.id}`,
        subtitle: `${farmName(r.farmId)} · ${r.metric || '环境指标'}`,
        service: 'agri-alert',
        kind: 'alert',
        route: '/alert',
        steps: ['agri-alert · 校验告警状态', 'agri-alert · 写入处理人与闭环时间', '本地 · 刷新告警看板'],
        completeMessage: '告警已标记处理'
      },
      async ({ update }) => {
        update(36);
        await api.handleRecord(r.id, auth.user?.realName || '管理员');
        update(78);
        await loadData(false);
        update(94);
      }
    );
    toast(`告警 #${r.id} 已完成闭环处理`, 'success');
  } catch (e) {
    toast('处理失败：' + e.message, 'error');
  }
}

async function check() {
  if (checking.value) return;
  const farm = farms.value[0];
  if (!farm) return toast('暂无农场可巡检', 'warn');
  checking.value = true;
  try {
    const created = await trackTask(
      {
        title: '规则阈值巡检',
        subtitle: `${farm.name} · agri-resource → agri-alert`,
        service: 'agri-alert',
        kind: 'alert',
        route: '/alert',
        steps: ['agri-resource · 拉取地块最新环境值', 'agri-alert · 阈值比对与 30 分钟去重', 'agri-alert · 生成告警记录'],
        tone: (list) => (Array.isArray(list) && list.length ? 'warn' : 'success'),
        completeMessage: (list) => (Array.isArray(list) && list.length ? `新增 ${list.length} 条告警` : '巡检完成，各项指标正常')
      },
      async ({ update }) => {
        update(26);
        const res = await api.runCheck(farm.id);
        update(74);
        await loadData(false);
        update(92);
        return res || [];
      }
    );
    if (created.length) toast(`巡检完成，新增 ${created.length} 条告警，请及时处理`, 'warn');
    else toast('巡检完成，各项指标处于阈值范围内', 'success');
  } catch (e) {
    toast('巡检失败：' + e.message, 'error');
  } finally {
    checking.value = false;
  }
}

/** 一键巡检：环境阈值 + 设备离线/心跳/执行器失联，一次跑完 */
async function checkAll() {
  if (checkingAll.value) return;
  const farm = farms.value[0];
  if (!farm) return toast('暂无农场可巡检', 'warn');
  checkingAll.value = true;
  try {
    const res = await trackTask(
      {
        title: '全类目告警巡检',
        subtitle: `${farm.name} · 环境阈值 + 设备状态`,
        service: 'agri-alert',
        kind: 'alert',
        route: '/alert',
        steps: ['agri-resource · 拉取最新环境值比对阈值', 'agri-device · 设备清单与心跳校验', 'agri-alert · 分类去重后写入告警'],
        tone: (r) => (r && r.total ? 'warn' : 'success'),
        completeMessage: (r) => (r && r.total ? `新增 ${r.total} 条告警（环境 ${r.envCount || 0} · 设备 ${r.deviceCount || 0}）` : '巡检完成，无新增告警')
      },
      async ({ update }) => {
        update(24);
        const r = await api.runCheckAll(farm.id);
        update(78);
        await loadData(false);
        update(94);
        return r || { envCount: 0, deviceCount: 0, total: 0 };
      }
    );
    if (res.envError) toast('环境巡检异常：' + res.envError, 'error');
    if (res.deviceError) toast('设备巡检异常：' + res.deviceError, 'error');
    if (res.total) toast(`新增 ${res.total} 条告警（环境 ${res.envCount || 0} · 设备 ${res.deviceCount || 0}）`, 'warn');
    else toast('巡检完成，环境与设备均未触发新告警', 'success');
  } catch (e) {
    toast('巡检失败：' + e.message, 'error');
  } finally {
    checkingAll.value = false;
  }
}

function refresh() {
  if (loading.value) return;
  trackTask(
    {
      title: '刷新告警数据',
      subtitle: '规则与告警记录同步',
      service: 'agri-alert',
      kind: 'sync',
      route: '/alert',
      completeMessage: '告警数据已刷新'
    },
    async ({ update }) => {
      update(40);
      await loadData(false);
      update(90);
    }
  )
    .then(() => toast('告警数据已刷新', 'success'))
    .catch((e) => toast('刷新失败：' + e.message, 'error'));
}

function traceSelect(step, i) {
  const r = selected.value;
  if (!r) return;
  if (i === 0) {
    drawerOpen.value = false;
    router.push({ path: '/data', query: { farmId: r.farmId } });
  } else if (i === 2) {
    drawerOpen.value = false;
    router.push({ path: '/resource', query: { farmId: r.farmId } });
  }
}

onMounted(() => loadData());
</script>

<template>
  <section class="view alert-view">
    <PageHead
      eyebrow="ALERT OPERATIONS BOARD · CLOSED-LOOP GOVERNANCE"
      title="告警看板"
      service="agri-alert"
      icon="alert"
    >
      <template #meta>
        <span class="meta-chip"><i class="live-dot"></i>环境 {{ envOpen }} · 设备 {{ deviceOpen }} · 系统 {{ systemOpen }} 待处理</span>
        <span class="meta-chip"><Icon name="shield" :size="13" />{{ rules.length }} 条阈值规则生效</span>
        <span class="meta-chip"><Icon name="clock" :size="13" />最近加载 {{ fmtDate(new Date().toISOString()) }}</span>
      </template>
      <template #actions>
        <button type="button" class="btn ghost" @click="refresh"><Icon name="refresh" :size="15" />刷新</button>
        <button type="button" class="btn primary" :disabled="checkingAll" @click="checkAll">
          <Icon name="scan" :size="15" :anim="checkingAll ? '' : 'pulse'" :active="checkingAll" />
          {{ checkingAll ? '巡检中…' : '一键巡检' }}
        </button>
        <button type="button" class="btn ghost" :disabled="checking" @click="check">
          <Icon name="sliders" :size="15" :anim="checking ? '' : 'pulse'" :active="checking" />
          {{ checking ? '比对中…' : '规则巡检' }}
        </button>
      </template>
    </PageHead>

    <div class="cards cards-4">
      <StatCard label="未处理告警" icon="alert" tone="amber" :value="unhandled" unit="条" :progress="records.length ? Math.round((unhandled / records.length) * 100) : 0" :stage="unhandled ? 'warn' : 'complete'" :sub="`环境 ${envOpen} · 设备 ${deviceOpen} · 系统 ${systemOpen}`" :delay="0" />
      <StatCard label="严重告警" icon="warning" tone="rose" :value="severe" unit="条" :progress="severe ? 100 : 0" :stage="severe ? 'error' : 'complete'" sub="需要优先处理的未闭环严重项" :delay="50" />
      <StatCard label="闭环率" icon="circle-check" :value="handledPct" unit="%" :progress="handledPct" :stage="handledPct >= 80 ? 'complete' : 'warn'" :sub="`已处理 ${handled} 条 · 待处理 ${unhandled} 条`" :delay="100" />
      <StatCard label="设备告警" icon="device" tone="blue" :value="deviceOpen" unit="条" :sub="`离线 / 心跳超时 / 执行器失联`" :delay="150" />
    </div>

    <div class="alert-grid">
      <div class="panel alert-list-panel" v-spring-reveal="{ delay: 60, y: 16 }">
        <div class="panel-head">
          <div>
            <h3>告警记录</h3>
          </div>
          <div class="alert-filters">
            <SegmentedControl v-model="categoryFilter" :options="categoryOptions" size="sm" aria-label="告警类别筛选" />
            <SegmentedControl v-model="statusFilter" :options="statusOptions" size="sm" aria-label="处理状态筛选" />
            <SegmentedControl v-model="levelFilter" :options="levelOptions" size="sm" aria-label="告警级别筛选" />
          </div>
        </div>

        <div class="alert-feed" :class="{ 'is-loading': loading }">
          <article
            v-for="(r, i) in filtered"
            :key="r.id"
            class="alert-card"
            :class="[`lv-${r.level}`, { handled: r.status === 1, active: selectedId === r.id && drawerOpen }]"
            v-spring-reveal="{ delay: i * 40, y: 12, scale: 0.99 }"
            v-spring-hover="{ y: -2, scale: 1.006 }"
            tabindex="0"
            role="button"
            @click="openDetail(r)"
            @keydown.enter="openDetail(r)"
          >
            <span class="ac-rail" aria-hidden="true"></span>
            <div class="ac-main">
              <div class="ac-top">
                <span class="alert-level" :class="`lv-${r.level}`"><i></i>{{ levelText[r.level] || '提示' }}</span>
                <span class="ac-category" :class="`cat-${(r.category || 'ENV').toLowerCase()}`">
                  <Icon :name="categoryOf(r).icon" :size="11" />{{ categoryOf(r).label }}
                </span>
                <span class="ac-metric">{{ r.metric }}<template v-if="r.value !== null && r.value !== undefined"> · {{ fmtNum(r.value, 1) }}</template></span>
                <span class="ac-farm"><Icon name="map-pin" :size="12" />{{ farmName(r.farmId) }}</span>
                <span class="ac-time">{{ fmtDate(r.createTime) }}</span>
                <StatusTag type="status" :status="r.status" />
              </div>
              <p class="ac-content">{{ r.content }}</p>
              <div class="ac-foot">
                <span>
                  <template v-if="r.category === 'DEVICE'">设备 {{ r.deviceNo || '—' }}</template>
                  <template v-else-if="r.ruleId">规则 #{{ r.ruleId }} · 设备 {{ r.deviceNo || '—' }}</template>
                  <template v-else>{{ categoryOf(r).label }}类 · 服务推送</template>
                </span>
                <span v-if="r.status === 1" class="ac-handler"><Icon name="check" :size="12" />{{ r.handler || '管理员' }} · {{ fmtDate(r.handleTime) }}</span>
                <span v-else class="ac-actions" @click.stop>
                  <button type="button" class="btn primary xs" @click="handle(r)">
                    <Icon name="check" :size="12" />标记处理
                  </button>
                  <button type="button" class="btn ghost xs" @click="openDetail(r)">
                    详情 <Icon name="arrow-right" :size="12" />
                  </button>
                </span>
              </div>
            </div>
          </article>
          <div v-if="!filtered.length && !loading" class="empty-state">
            <Icon name="circle-check" :size="26" />
            <p>当前筛选下没有告警记录，系统运行平稳。</p>
            <button type="button" class="btn ghost sm" @click="statusFilter = 'all'; levelFilter = 'all'; categoryFilter = 'all'">重置筛选</button>
          </div>
        </div>
      </div>

      <aside class="alert-side">
        <div class="panel rules-panel" v-spring-reveal="{ delay: 110, y: 16 }">
          <div class="panel-head">
            <div>
              <h3>环境阈值规则</h3>
            </div>
          </div>
          <div class="rule-list">
            <div v-for="(rule, i) in rules" :key="rule.id" class="rule-card" v-spring-reveal="{ delay: i * 40, y: 10, scale: 0.99 }">
              <div class="rule-head">
                <div>
                  <b>{{ rule.metric }}</b>
                  <small>{{ farmName(rule.farmId) }}</small>
                </div>
                <div class="rule-tags">
                  <StatusTag type="level" :level="rule.level" />
                  <span class="tag" :class="rule.enabled === 1 ? '' : 'gray'"><i class="tag-dot"></i>{{ rule.enabled === 1 ? '启用' : '停用' }}</span>
                </div>
              </div>
              <div class="rule-bar">
                <span class="rule-zone" :style="ruleZone(rule)"></span>
                <i class="rule-mark lo" :style="{ left: ruleZone(rule).left }"></i>
                <i class="rule-mark hi" :style="{ left: `calc(${ruleZone(rule).left} + ${ruleZone(rule).width})` }"></i>
              </div>
              <div class="rule-range">
                <span>下限 <b>{{ fmtNum(rule.minValue, 1) }}</b></span>
                <span class="rule-opt">安全区间 {{ fmtNum(rule.minValue, 1) }} ~ {{ fmtNum(rule.maxValue, 1) }}</span>
                <span>上限 <b>{{ fmtNum(rule.maxValue, 1) }}</b></span>
              </div>
            </div>
            <div v-if="!rules.length" class="empty-inline">暂无阈值规则</div>
          </div>
        </div>

        <div class="panel alert-note-panel" v-spring-reveal="{ delay: 160, y: 16 }">
          <div class="alert-note">
            <span class="an-ico"><Icon name="shield" :size="18" anim="breathe" :active="true" /></span>
            <div style="flex: 1">
              <b>告警来源分布</b>
              <div class="src-list">
                <div><span><Icon name="data" :size="12" />环境指标越界</span><b>{{ envOpen }}</b></div>
                <div><span><Icon name="device" :size="12" />设备离线 / 故障</span><b>{{ deviceOpen }}</b></div>
                <div><span><Icon name="shield" :size="12" />系统 / 推演风险</span><b>{{ systemOpen }}</b></div>
              </div>
            </div>
          </div>
        </div>
      </aside>
    </div>

    <!-- 告警详情抽屉：Interactive Dismiss + Liquid Glass -->
    <DismissPanel
      v-model:open="drawerOpen"
      side="right"
      :title="selected ? `告警 #${selected.id} · ${selected.metric || '环境指标'}` : '告警详情'"
      eyebrow="AGRI-ALERT · TRACE DETAIL"
      :subtitle="selected ? `${farmName(selected.farmId)} · ${fmtDate(selected.createTime)}` : ''"
      width="440px"
    >
      <template v-if="selected">
        <div class="drawer-status-row">
          <StatusTag type="level" :level="selected.level" />
          <StatusTag type="status" :status="selected.status" />
          <span class="ac-category" :class="`cat-${(selected.category || 'ENV').toLowerCase()}`">
            <Icon :name="categoryOf(selected).icon" :size="11" />{{ categoryOf(selected).label }}类告警
          </span>
          <span class="tag gray"><i class="tag-dot"></i>{{ selected.deviceNo || '未知设备' }}</span>
        </div>

        <div class="drawer-alert-hero" :class="`lv-${selected.level}`">
          <span class="dah-ico"><Icon name="warning" :size="20" anim="wobble" :active="true" /></span>
          <div>
            <b>{{ selected.content }}</b>
            <small>
              {{ selected.metric }}
              <template v-if="selected.value !== null && selected.value !== undefined"> 当前值 {{ fmtNum(selected.value, 2) }}</template>
              <template v-if="selected.ruleId"> · 规则 #{{ selected.ruleId }}</template>
              <template v-else> · 设备状态类，无阈值规则</template>
            </small>
          </div>
        </div>

        <div class="drawer-kv">
          <div><span>所属农场 / 地块</span><b>{{ farmName(selected.farmId) }}</b></div>
          <div><span>关联设备</span><b>{{ selected.deviceNo || '—' }}</b></div>
          <div><span>触发时间</span><b>{{ fmtDate(selected.createTime) }}</b></div>
          <div><span>处理状态</span><b>{{ selected.status === 1 ? '已处理' : '待处理' }}</b></div>
          <div v-if="selected.status === 1"><span>处理人</span><b>{{ selected.handler || '—' }}</b></div>
          <div v-if="selected.status === 1"><span>处理时间</span><b>{{ fmtDate(selected.handleTime) }}</b></div>
        </div>

        <template v-if="selectedRule">
          <div class="rd-section-head"><span><Icon name="sliders" :size="14" /> 命中规则</span><em>级别 {{ levelText[selectedRule.level] }}</em></div>
          <div class="drawer-rule">
            <div class="drawer-rule-head"><b>{{ selectedRule.metric }}</b><span>{{ fmtNum(selectedRule.minValue, 1) }} ~ {{ fmtNum(selectedRule.maxValue, 1) }}</span></div>
            <VariableProgress
              :value="selected.value < selectedRule.minValue ? 12 : selected.value > selectedRule.maxValue ? 94 : 50"
              :stage="selected.level === 3 ? 'error' : selected.level === 2 ? 'warn' : 'running'"
              :segments="18"
              :height="7"
            />
            <small>当前值 {{ fmtNum(selected.value, 2) }}，{{ selected.value > selectedRule.maxValue ? '高于上限' : '低于下限' }}，建议结合环境分析排查设备与作物状态。</small>
          </div>
        </template>

        <div class="rd-section-head"><span><Icon name="scan" :size="14" /> 溯源链路</span><em>点击节点下钻</em></div>
        <TraceRail :steps="drawerSteps" compact @select="traceSelect" />

        <div class="drawer-actions">
          <button v-if="selected.status === 0" type="button" class="btn primary" @click="handle(selected)">
            <Icon name="check" :size="15" /> 标记为已处理
          </button>
          <button type="button" class="btn ghost" @click="drawerOpen = false; router.push({ path: '/data', query: { farmId: selected.farmId } })">
            <Icon name="data" :size="14" /> 环境分析
          </button>
          <button type="button" class="btn ghost" @click="drawerOpen = false; router.push({ path: '/resource', query: { farmId: selected.farmId } })">
            <Icon name="layers" :size="14" /> 资源台账
          </button>
        </div>
      </template>
      <div v-else class="empty-state"><p>请选择一条告警记录</p></div>
    </DismissPanel>
  </section>
</template>
