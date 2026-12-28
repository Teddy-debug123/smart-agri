<script setup>
/**
 * 环境推演页：6/12/24h 逐点环境推演、预胁迫窗口与调控预案下发
 */
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue';
import PageHead from '../components/PageHead.vue';
import Icon from '../components/Icon.vue';
import EnvTimelineCanvas from '../components/EnvTimelineCanvas.vue';
import * as api from '../api';
import { useToast } from '../composables/useToast';
import { fmtDate, fmtNum } from '../utils/format';

const { toast } = useToast();
const METRICS = [
  { code: 'TEMP', name: '温度', icon: 'thermometer' },
  { code: 'HUMIDITY', name: '湿度', icon: 'drop' },
  { code: 'SOIL_MOISTURE', name: '土壤湿度', icon: 'drop' },
  { code: 'LIGHT', name: '光照', icon: 'sun' }
];
const LEVEL_TEXT = { NONE: '正常', LOW: '轻度', MEDIUM: '中度', HIGH: '重度' };
const LEVEL_TONE = { NONE: 'ok', LOW: 'watch', MEDIUM: 'warn', HIGH: 'danger' };
const TYPE_TEXT = { HEAT: '高温', DROUGHT: '干旱', HIGH_LIGHT: '强光', LOW_LIGHT: '弱光', HUMID_STUFFY: '高湿闷棚' };
const STATUS_TEXT = { QUEUED: '排队中', RUNNING: '推演中', DONE: '已完成', FAILED: '失败' };

const farms = ref([]);
const farmId = ref('');
const horizon = ref(24);
const metric = ref('TEMP');
const task = ref(null);
const tasks = ref([]);
const overview = ref(null);
const loading = ref(false);
const previewPlanId = ref(null);
let pollTimer = null;

const anchor = computed(() => task.value?.summary?.anchor || '');
const riskLevel = computed(() => task.value?.summary?.preStressLevel || 'NONE');
const windows = computed(() => task.value?.prechecks || []);
const plans = computed(() => task.value?.plans || []);

async function loadFarms() {
  try {
    farms.value = (await api.listFarms()) || [];
    if (!farmId.value && farms.value.length) farmId.value = farms.value[0].id;
  } catch (e) {
    toast('地块加载失败：' + e.message, 'error');
  }
}

async function loadTasks() {
  if (!farmId.value) return;
  loading.value = true;
  try {
    const page = await api.listForecastTasks({ parcelId: farmId.value, size: 10 });
    tasks.value = page?.records || [];
    const latest = await api.getLatestForecast(farmId.value);
    if (latest) task.value = latest;
    else if (tasks.value.length) task.value = await api.getForecastTask(tasks.value[0].id);
    else task.value = null;
  } catch (e) {
    toast('推演任务加载失败：' + e.message, 'error');
  } finally {
    loading.value = false;
  }
}

async function loadStats() {
  try {
    overview.value = await api.forecastOverview();
  } catch (e) {
    /* 统计非关键 */
  }
}

async function selectTask(row) {
  try {
    task.value = await api.getForecastTask(row.id);
  } catch (e) {
    task.value = row;
  }
}

function stopPolling() {
  if (pollTimer) {
    clearTimeout(pollTimer);
    pollTimer = null;
  }
}

async function createTask() {
  if (!farmId.value || loading.value) return;
  loading.value = true;
  stopPolling();
  previewPlanId.value = null;
  try {
    const created = await api.createForecastTask({
      parcelId: Number(farmId.value),
      horizonHours: horizon.value,
      scenario: 'NORMAL'
    });
    toast('推演任务已排队', 'info');
    let tries = 0;
    const poll = async () => {
      tries += 1;
      try {
        const res = await api.getForecastTask(created.id);
        task.value = res;
        if (res.status === 'DONE') {
          loading.value = false;
          toast('推演完成', res.prechecks?.length ? 'warn' : 'success');
          await Promise.all([loadTasks(), loadStats()]);
          return;
        }
        if (res.status === 'FAILED') {
          loading.value = false;
          toast('推演失败：' + (res.errorMsg || '未知原因'), 'error');
          return;
        }
      } catch (e) {
        /* 继续轮询 */
      }
      if (tries >= 24) {
        loading.value = false;
        toast('推演仍在计算，请稍后刷新', 'info');
        return;
      }
      pollTimer = setTimeout(poll, 2500);
    };
    pollTimer = setTimeout(poll, 1200);
  } catch (e) {
    loading.value = false;
    toast('任务创建失败：' + e.message, 'error');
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
  try {
    const res = await api.applyForecastPlan(plan.id);
    if (res?.success) {
      toast('预案已下发设备执行', 'success');
      await loadTasks();
    } else {
      toast('下发未成功：' + (res?.message || '设备服务不可用'), 'error');
    }
  } catch (e) {
    toast('下发失败：' + e.message, 'error');
  }
}

watch(farmId, () => {
  stopPolling();
  task.value = null;
  loadTasks();
});

onMounted(async () => {
  await loadFarms();
  await Promise.all([loadTasks(), loadStats()]);
});
onBeforeUnmount(stopPolling);
</script>

<template>
  <section class="view forecast-view">
    <PageHead
      eyebrow="ENVIRONMENT FORECAST"
      title="环境推演"
      desc="结合长周期历史时序、外部气象与温室围护参数，输出未来 6/12/24 小时逐点环境曲线，自动送入胁迫服务做预胁迫推演，并生成三套可切换调控预案。"
      service="agri-env-forecast"
      icon="cloud"
    >
      <template #meta>
        <span class="meta-chip"><Icon name="activity" :size="13" />任务 {{ overview?.total || 0 }}</span>
        <span class="meta-chip"><Icon name="check" :size="13" />已完成 {{ overview?.doneCount || 0 }}</span>
        <span class="meta-chip"><Icon name="cloud" :size="13" />降级 {{ overview?.degradeCount || 0 }} 次</span>
      </template>
      <template #actions>
        <button type="button" class="btn primary" :disabled="loading" @click="createTask">
          <Icon name="play" :size="15" :anim="loading ? 'pulse' : ''" :active="loading" />
          {{ loading ? '推演中…' : '生成推演' }}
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
        <button v-for="h in [6, 12, 24]" :key="h" type="button" class="range-chip" :class="{ on: horizon === h }" @click="horizon = h">
          {{ h }}h
        </button>
      </div>
      <span class="toolbar-note">
        <Icon name="info" :size="13" />
        气象源未配置时自动降级为本地趋势外推，结果标注「参考性预报」
      </span>
    </div>

    <div class="fc-grid">
      <section class="panel">
        <div class="panel-head">
          <div>
            <h3>推演曲线 · {{ task?.horizonHours || horizon }} 小时</h3>
            <p>
              {{ task ? `任务 ${task.taskNo} · ${STATUS_TEXT[task.status] || task.status}` : '尚未生成推演任务' }}
              <template v-if="task?.confidenceLevel"> · 置信度 {{ task.confidenceLevel }}</template>
              <template v-if="task?.degradeMode"> · 已降级</template>
            </p>
          </div>
          <div class="metric-chips">
            <button v-for="m in METRICS" :key="m.code" type="button" class="metric-chip" :class="{ on: metric === m.code }" @click="metric = m.code">
              <Icon :name="m.icon" :size="13" />{{ m.name }}
            </button>
          </div>
        </div>

        <div class="fc-canvas-wrap">
          <EnvTimelineCanvas
            :channels="[]"
            :forecast-channels="task?.channels || []"
            :metric="metric"
            :anchor="anchor"
            :bands="[]"
            :thresholds="{}"
            :loading="loading"
            :height="300"
          />
        </div>

        <div v-if="windows.length" class="fc-windows" style="margin-top: 10px">
          <div class="rx-head"><span>预胁迫窗口</span><em>{{ windows.length }} 个</em></div>
          <div v-for="(w, i) in windows" :key="i" class="fc-window" :class="`ev-${LEVEL_TONE[w.stressLevel]}`">
            <b>{{ TYPE_TEXT[w.stressType] || w.stressType }}</b>
            <span>{{ fmtDate(w.start, 'time') }} ~ {{ fmtDate(w.end, 'time') }}</span>
            <em>{{ LEVEL_TEXT[w.stressLevel] }} · 概率 {{ Math.round((w.probability || 0) * 100) }}%</em>
          </div>
        </div>
        <div v-else-if="task?.status === 'DONE'" class="empty-inline">未来窗口未识别到预胁迫，维持常规调控即可</div>

        <div class="dx-metrics" style="margin-top: 10px">
          <div><span>预胁迫等级</span><b class="as-text">{{ LEVEL_TEXT[riskLevel] }}</b></div>
          <div><span>推演锚点</span><b class="as-text">{{ fmtDate(anchor) }}</b></div>
          <div><span>预计点位</span><b>{{ task?.summary?.pointCount || 0 }}</b></div>
          <div><span>气象来源</span><b class="as-text">{{ task?.degradeMode ? '本地趋势' : task ? '外部气象' : '—' }}</b></div>
        </div>
      </section>

      <div style="display: flex; flex-direction: column; gap: 14px">
        <section class="panel">
          <div class="panel-head">
            <div><h3>调控预案</h3><p>保守 / 节能 / 优先保作物，可预览后人工确认下发。</p></div>
          </div>
          <div v-if="plans.length" class="fc-plans">
            <article v-for="p in plans" :key="p.id" class="plan-card" :class="{ applied: p.status === 'APPLIED' }">
              <div class="plan-top">
                <b>{{ p.planTypeLabel }} · {{ p.title }}</b>
                <span class="plan-risk" :class="`lv-${LEVEL_TONE[p.riskLevel] || 'ok'}`">{{ LEVEL_TEXT[p.riskLevel] || '低' }}</span>
              </div>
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
          <div v-else class="side-empty">
            <Icon name="cloud" :size="22" />
            <p>生成推演后自动产出三套可切换预案。</p>
          </div>
        </section>

        <section class="panel">
          <div class="panel-head">
            <div><h3>推演任务</h3><p>任务状态持久化，支持复盘推演偏差。</p></div>
          </div>
          <div class="dx-list">
            <div
              v-for="t in tasks"
              :key="t.id"
              class="dx-row"
              :class="{ 'is-current': task?.id === t.id }"
              @click="selectTask(t)"
            >
              <span class="level-pill" :class="`lv-${t.status === 'DONE' ? 'ok' : t.status === 'FAILED' ? 'danger' : 'watch'}`">
                {{ STATUS_TEXT[t.status] || t.status }}
              </span>
              <div class="row-main">
                <b>{{ t.taskNo }}</b>
                <p>{{ t.horizonHours }}h 推演 · 置信度 {{ t.confidenceLevel || '—' }} · 预案 {{ t.plans?.length || 0 }} 套</p>
              </div>
              <div class="row-side">
                <div>{{ fmtDate(t.finishedAt || t.queuedAt, 'time') }}</div>
                <div>{{ fmtNum(t.summary?.pointCount, 0) }} 点</div>
              </div>
            </div>
            <div v-if="!tasks.length" class="side-empty">
              <Icon name="history" :size="22" />
              <p>暂无推演任务记录。</p>
            </div>
          </div>
        </section>
      </div>
    </div>
  </section>
</template>
