<script setup>
/**
 * 胁迫诊断页：累积胁迫结论、根因溯源与分级处方下发
 */
import { computed, onMounted, ref, watch } from 'vue';
import PageHead from '../components/PageHead.vue';
import Icon from '../components/Icon.vue';
import * as api from '../api';
import { useToast } from '../composables/useToast';
import { fmtDate, fmtNum } from '../utils/format';

const { toast } = useToast();
const LEVEL_TEXT = { NONE: '正常', LOW: '轻度', MEDIUM: '中度', HIGH: '重度' };
const LEVEL_TONE = { NONE: 'ok', LOW: 'watch', MEDIUM: 'warn', HIGH: 'danger' };
const TYPE_TEXT = { HEAT: '高温', DROUGHT: '干旱', HIGH_LIGHT: '强光', LOW_LIGHT: '弱光', HUMID_STUFFY: '高湿闷棚' };
const ROOT_TEXT = {
  NATURAL_WEATHER: '自然天气导致',
  DEVICE_INACTIVE: '调控设备未动作',
  MIXED: '天气与设备叠加',
  UNKNOWN: '待人工核实'
};

const farms = ref([]);
const farmId = ref('');
const level = ref('');
const diagnoses = ref([]);
const selected = ref(null);
const overview = ref(null);
const tolerances = ref(null);
const loading = ref(false);
const diagnosing = ref(false);

const pending = computed(() => overview.value?.pendingPrescriptions || 0);
const severeCount = computed(() => {
  const c = overview.value?.levelCount || {};
  return Number(c.MEDIUM || 0) + Number(c.HIGH || 0);
});

async function loadFarms() {
  try {
    farms.value = (await api.listFarms()) || [];
    if (!farmId.value && farms.value.length) farmId.value = farms.value[0].id;
  } catch (e) {
    toast('地块加载失败：' + e.message, 'error');
  }
}

async function loadList() {
  if (!farmId.value) return;
  loading.value = true;
  try {
    const page = await api.listStressDiagnoses({
      parcelId: farmId.value,
      size: 12,
      stressLevel: level.value || undefined
    });
    diagnoses.value = page?.records || [];
    if (diagnoses.value.length) {
      await selectDiagnosis(diagnoses.value[0]);
    } else {
      selected.value = null;
    }
  } catch (e) {
    diagnoses.value = [];
    toast('诊断记录加载失败：' + e.message, 'error');
  } finally {
    loading.value = false;
  }
}

async function loadStats() {
  try {
    overview.value = await api.stressOverview();
    tolerances.value = await api.stressTolerances();
  } catch (e) {
    /* 统计降级不影响主流程 */
  }
}

async function selectDiagnosis(row) {
  try {
    selected.value = await api.stressDiagnosisDetail(row.id);
  } catch (e) {
    selected.value = row;
  }
}

async function diagnoseNow() {
  if (!farmId.value || diagnosing.value) return;
  diagnosing.value = true;
  try {
    const res = await api.diagnoseStress({ parcelId: Number(farmId.value), mode: 'REALTIME', force: true });
    toast(`诊断完成：${LEVEL_TEXT[res.stressLevel]}`, res.stressLevel === 'NONE' ? 'success' : 'warn');
    await Promise.all([loadList(), loadStats()]);
  } catch (e) {
    toast('诊断失败：' + e.message, 'error');
  } finally {
    diagnosing.value = false;
  }
}

async function dispatch(rx) {
  try {
    const res = await api.dispatchPrescription(rx.id);
    if (res?.success) {
      toast('处方已下发农户任务', 'success');
      if (selected.value) selected.value = await api.stressDiagnosisDetail(selected.value.id);
      await loadStats();
    } else {
      toast('下发失败：' + (res?.message || '用户服务不可用'), 'error');
    }
  } catch (e) {
    toast('处方下发失败：' + e.message, 'error');
  }
}

watch([farmId, level], () => loadList());
onMounted(async () => {
  await loadFarms();
  await Promise.all([loadList(), loadStats()]);
});
</script>

<template>
  <section class="view stress-view">
    <PageHead
      eyebrow="STRESS DIAGNOSIS"
      title="胁迫诊断"
      desc="基于作物生理累积胁迫模型，区分瞬时超限与持续累积伤害，识别高温、干旱、强光、弱光、高湿闷棚五类胁迫，并给出根因溯源与分级农事处方。"
      service="agri-stress"
      icon="shield"
    >
      <template #meta>
        <span class="meta-chip"><Icon name="target" :size="13" />阈值托管 Nacos</span>
        <span class="meta-chip"><Icon name="warning" :size="13" />中重度 {{ severeCount }}</span>
        <span class="meta-chip"><Icon name="user" :size="13" />待下发处方 {{ pending }}</span>
      </template>
      <template #actions>
        <button type="button" class="btn primary" :disabled="diagnosing" @click="diagnoseNow">
          <Icon name="shield" :size="15" :anim="diagnosing ? 'pulse' : ''" :active="diagnosing" />
          {{ diagnosing ? '诊断中…' : '立即诊断' }}
        </button>
      </template>
    </PageHead>

    <div class="env-toolbar panel">
      <label class="inline-select">
        <span><Icon name="map-pin" :size="14" /> 地块</span>
        <select v-model="farmId">
          <option v-for="f in farms" :key="f.id" :value="f.id">{{ f.name }}</option>
        </select>
      </label>
      <div class="range-chips">
        <button v-for="l in [['', '全部'], ['MEDIUM', '中度以上'], ['HIGH', '重度']]" :key="l[0]" type="button" class="range-chip" :class="{ on: level === l[0] }" @click="level = l[0]">
          {{ l[1] }}
        </button>
      </div>
      <span class="toolbar-note">
        <Icon name="info" :size="13" />
        平均累积指数 {{ fmtNum(overview?.avgIndex, 1) }} · 模型会剔除传感器漂移样本
      </span>
    </div>

    <div class="stress-grid">
      <section class="panel">
        <div class="panel-head">
          <div>
            <h3>诊断记录</h3>
            <p>按最新采集时刻滚动计算，点击查看单类胁迫明细与处方。</p>
          </div>
          <span class="mini-tag">{{ diagnoses.length }} 条</span>
        </div>
        <div class="dx-list">
          <div
            v-for="d in diagnoses"
            :key="d.id"
            class="dx-row"
            :class="{ 'is-current': selected?.id === d.id }"
            v-spring-hover="{ y: -2 }"
            @click="selectDiagnosis(d)"
          >
            <span class="level-pill" :class="`lv-${LEVEL_TONE[d.stressLevel]}`">{{ LEVEL_TEXT[d.stressLevel] }}</span>
            <div class="row-main">
              <b>{{ TYPE_TEXT[d.dominantType] || '环境平稳' }} · {{ d.cropName }}{{ d.growthStage ? ' · ' + d.growthStage : '' }}</b>
              <p>{{ d.summary }}</p>
            </div>
            <div class="row-side">
              <div>{{ fmtDate(d.windowEnd, 'time') }}</div>
              <div>累积 {{ d.accumulatedMinutes || 0 }} min</div>
            </div>
          </div>
          <div v-if="!diagnoses.length && !loading" class="side-empty">
            <Icon name="shield" :size="24" />
            <p>该地块暂无诊断记录，点击「立即诊断」生成结论。</p>
          </div>
        </div>
      </section>

      <section class="panel">
        <div class="panel-head">
          <div>
            <h3>诊断详情</h3>
            <p>根因、累积时长、处方与关联执行器状态。</p>
          </div>
        </div>
        <template v-if="selected">
          <div class="dx-head">
            <div class="dx-title">
              <span class="dx-eyebrow">{{ selected.diagnosisNo }}</span>
              <h3>{{ TYPE_TEXT[selected.dominantType] || '环境平稳' }}</h3>
              <p>{{ selected.summary }}</p>
            </div>
            <span class="level-pill" :class="`lv-${LEVEL_TONE[selected.stressLevel]}`">{{ LEVEL_TEXT[selected.stressLevel] }}</span>
          </div>
          <div class="dx-metrics">
            <div><span>累积时长</span><b>{{ selected.accumulatedMinutes || 0 }} <small>分钟</small></b></div>
            <div><span>累积指数</span><b>{{ fmtNum(selected.accumulateIndex, 1) }}</b></div>
            <div><span>根因</span><b class="as-text">{{ ROOT_TEXT[selected.rootCause] || '待核实' }}</b></div>
            <div><span>瞬时超限</span><b class="as-text">{{ selected.instantExceeded ? '存在' : '无' }}</b></div>
          </div>

          <div v-if="selected.events?.length" class="dx-events" style="margin-top: 10px">
            <div v-for="e in selected.events" :key="e.stressType" class="dx-event" :class="`ev-${LEVEL_TONE[e.stressLevel]}`">
              <div class="ev-top"><b>{{ TYPE_TEXT[e.stressType] }}</b><span>{{ LEVEL_TEXT[e.stressLevel] }}</span></div>
              <div class="ev-meta">
                <span>累积 {{ e.accumulatedMinutes }} 分钟</span>
                <span>峰值 {{ fmtNum(e.peakValue, 1) }} / 阈值 {{ fmtNum(e.thresholdValue, 1) }}</span>
                <span>{{ fmtDate(e.startedAt, 'time') }} ~ {{ fmtDate(e.endedAt, 'time') }}</span>
              </div>
            </div>
          </div>

          <div class="rx-block" style="margin-top: 10px">
            <div class="rx-head"><span>分级农事处方</span><em>{{ selected.prescriptions?.length || 0 }} 项</em></div>
            <div v-if="!selected.prescriptions?.length" class="empty-inline">该次诊断未生成处方</div>
            <article v-for="rx in selected.prescriptions" :key="rx.id" class="rx-card">
              <div class="rx-top">
                <b>{{ rx.title }}</b>
                <span class="rx-urgency" :class="rx.urgency.toLowerCase()">{{ rx.urgency === 'IMMEDIATE' ? '立即' : rx.urgency === 'TODAY' ? '今日' : '常规' }}</span>
              </div>
              <ul class="rx-actions"><li v-for="(a, i) in rx.actions" :key="i">{{ a }}</li></ul>
              <div class="rx-foot">
                <span class="rx-status" :class="rx.status.toLowerCase()">{{ rx.status === 'DISPATCHED' ? '已下发农户' : '待下发' }}</span>
                <button type="button" class="btn ghost sm" :disabled="rx.status === 'DISPATCHED'" @click="dispatch(rx)">
                  <Icon name="user" :size="13" /> 下发给农户
                </button>
              </div>
            </article>
          </div>
        </template>
        <div v-else class="side-empty">
          <Icon name="target" :size="24" />
          <p>选择左侧诊断记录查看详情。</p>
        </div>
      </section>
    </div>
  </section>
</template>
