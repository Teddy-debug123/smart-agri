<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue';
import { useRouter } from 'vue-router';
import PageHead from '../components/PageHead.vue';
import SegmentedControl from '../components/SegmentedControl.vue';
import VariableProgress from '../components/VariableProgress.vue';
import Icon from '../components/Icon.vue';
import {
  motion,
  setMotionEnabled,
  setIntensity,
  setPreset,
  updatePresetParams,
  resetPresetParams,
  resetMotionSettings,
  toggleTheme,
  resolveParams,
  createManagedSpring
} from '../motion/manager';
import { SPRING_PRESETS, clamp } from '../motion/spring';
import { useToast } from '../composables/useToast';
import { taskState, clearFinished, trackTask } from '../composables/useTasks';
import { health, checks, refreshHealth } from '../composables/useBackendHealth';
import { fmtDate } from '../utils/format';

const router = useRouter();
const { toast } = useToast();

/* ---------------- 动效控制项 ---------------- */
const presetOptions = [
  { value: 'snappy', label: 'Snappy', icon: 'zap' },
  { value: 'smooth', label: 'Smooth', icon: 'motion' },
  { value: 'bouncy', label: 'Bouncy', icon: 'spark' }
];
const intensityOptions = [
  { value: 'full', label: '完整' },
  { value: 'soft', label: '柔和' },
  { value: 'low', label: '极简' }
];
const intensityKey = computed(() => (motion.intensity >= 0.82 ? 'full' : motion.intensity >= 0.48 ? 'soft' : 'low'));
function setIntensityKey(v) {
  setIntensity(v === 'full' ? 1 : v === 'soft' ? 0.6 : 0.35);
}
const rawParams = computed(() => motion.params[motion.preset]);
const resolved = computed(() => resolveParams(motion.preset));
const presetDesc = computed(() => SPRING_PRESETS[motion.preset]?.desc || '');

function onParam(key, e) {
  updatePresetParams(motion.preset, { [key]: Number(e.target.value) });
}

/* 弹簧曲线预览：按当前物理参数积分绘制 x(t) */
const curvePath = computed(() => {
  const p = resolved.value;
  let x = 0;
  let v = 0;
  const h = 1 / 240;
  const pts = [];
  let min = 0;
  let max = 1;
  for (let i = 0; i <= 264; i++) {
    if (i % 3 === 0) {
      pts.push({ t: i / 240, x });
      min = Math.min(min, x);
      max = Math.max(max, x);
    }
    const a = (-p.stiffness * (x - 1) - p.damping * v) / p.mass;
    v += a * h;
    x += v * h;
  }
  const lo = Math.min(-0.12, min);
  const hi = Math.max(1.12, max);
  const yOf = (val) => 86 - ((val - lo) / (hi - lo)) * 72;
  const d = pts.map((pt, i) => `${i === 0 ? 'M' : 'L'}${((pt.t / 1.1) * 300).toFixed(1)} ${yOf(pt.x).toFixed(1)}`).join(' ');
  return { d, targetY: yOf(1).toFixed(1), top: yOf(hi).toFixed(1), bottom: yOf(lo).toFixed(1) };
});

/* 试放弹簧圆点 */
const springPos = ref(0);
const springTarget = ref(0);
let dotSpring = null;
function fireSpringDot() {
  springTarget.value = springTarget.value === 0 ? 1 : 0;
  if (dotSpring) dotSpring.destroy();
  dotSpring = createManagedSpring({
    from: springPos.value,
    to: springTarget.value,
    preset: motion.preset,
    onUpdate: (v) => {
      springPos.value = v;
    }
  });
}

/* ---------------- 服务健康 ---------------- */
const healthChecking = ref(false);
const serviceList = computed(() => (health.checked ? health.services : checks.map((c) => ({ ...c, up: true, ms: 0 }))));
const upCount = computed(() => serviceList.value.filter((s) => s.up).length);

function checkHealth() {
  if (healthChecking.value) return;
  healthChecking.value = true;
  trackTask(
    {
      title: '微服务健康巡检',
      subtitle: '9 个业务微服务 · 经网关探测',
      service: 'agri-gateway',
      kind: 'sync',
      route: '/system',
      steps: ['agri-gateway · 分发健康检查', '9 个微服务 · 探活与延迟采样', '本地 · 汇总拓扑状态'],
      completeMessage: '健康巡检完成'
    },
    async ({ update }) => {
      update(36);
      await refreshHealth();
      update(92);
    }
  )
    .then(() => toast(`健康巡检完成：${health.total - health.down.length}/${health.total} 个微服务在线`, health.down.length ? 'warn' : 'success'))
    .catch((e) => toast('巡检失败：' + e.message, 'error'))
    .finally(() => {
      healthChecking.value = false;
    });
}

function resetAll() {
  resetMotionSettings();
  toast('已恢复默认动效与主题设置', 'info');
}

function openTask(t) {
  if (t.route) router.push({ path: t.route, query: t.query || {} });
}

onMounted(() => {
  nextTick(() => refreshHealth());
});
onBeforeUnmount(() => {
  if (dotSpring) dotSpring.destroy();
});
</script>

<template>
  <section class="view system-view">
    <PageHead
      eyebrow="SYSTEM · ACCESSIBILITY · HEALTH"
      title="系统设置"
      desc="统一调节交互动效与双主题，支持一键关闭动效降低性能消耗；同时查看 10 个微服务的运行拓扑与延迟。"
      service="agri-gateway"
      icon="settings"
    >
      <template #meta>
        <span class="meta-chip"><i class="live-dot"></i>{{ upCount }} / {{ serviceList.length }} 个微服务在线</span>
        <span class="meta-chip"><Icon name="motion" :size="13" />当前预设 {{ SPRING_PRESETS[motion.preset].label }} · ζ={{ resolved.zeta.toFixed(2) }}</span>
        <span class="meta-chip"><Icon name="sliders" :size="13" />动效总开关{{ motion.enabled ? '开启' : '关闭' }} · 强度 {{ Math.round(motion.intensity * 100) }}%</span>
      </template>
      <template #actions>
        <button type="button" class="btn ghost" @click="resetAll"><Icon name="refresh" :size="15" />恢复默认设置</button>
        <button type="button" class="btn primary" :disabled="healthChecking" @click="checkHealth">
          <Icon name="activity" :size="15" :anim="healthChecking ? '' : 'pulse'" :active="healthChecking" />
          {{ healthChecking ? '巡检中…' : '微服务健康巡检' }}
        </button>
      </template>
    </PageHead>

    <div class="system-grid">
      <!-- 动效调度面板 -->
      <section class="panel motion-board" v-spring-reveal="{ y: 14 }">
        <div class="panel-head">
          <div>
            <h3>全局动效调度</h3>
            <p>参数修改立即写入 CSS 变量与所有页面的弹簧引擎，并持久化到本地。</p>
          </div>
          <button
            type="button"
            class="switch"
            :class="{ on: motion.enabled }"
            role="switch"
            :aria-checked="motion.enabled"
            aria-label="交互动效总开关"
            @click="setMotionEnabled(!motion.enabled)"
          >
            <i></i>
          </button>
        </div>

        <div class="mb-block">
          <div class="mb-label">
            <span><Icon name="gauge" :size="14" /> 动效强度（无障碍适配）</span>
            <em>{{ Math.round(motion.intensity * 100) }}% · {{ intensityKey === 'full' ? '标准' : '已降低' }}</em>
          </div>
          <SegmentedControl :model-value="intensityKey" :options="intensityOptions" size="sm" aria-label="动效强度" @update:model-value="setIntensityKey" />
          <p class="mb-hint">降低强度时自动抬高弹簧阻尼比、收敛过冲并减弱视差与粒子数量；关闭后所有状态直接落位。</p>
        </div>

        <div class="mb-block">
          <div class="mb-label">
            <span><Icon name="motion" :size="14" /> 弹簧物理预设</span>
            <em>{{ presetDesc }}</em>
          </div>
          <SegmentedControl :model-value="motion.preset" :options="presetOptions" aria-label="弹簧物理预设" @update:model-value="setPreset" />
          <div class="param-grid">
            <label class="param-slider">
              <span>刚度 stiffness <b>{{ Math.round(rawParams.stiffness) }}</b></span>
              <input type="range" min="60" max="760" step="10" :value="rawParams.stiffness" @input="onParam('stiffness', $event)" />
              <small>越大收敛越快，操作反馈越利落</small>
            </label>
            <label class="param-slider">
              <span>阻尼 damping <b>{{ Math.round(rawParams.damping) }}</b></span>
              <input type="range" min="6" max="80" step="1" :value="rawParams.damping" @input="onParam('damping', $event)" />
              <small>低于临界阻尼会产生回弹过冲</small>
            </label>
            <label class="param-slider">
              <span>质量 mass <b>{{ rawParams.mass.toFixed(2) }}</b></span>
              <input type="range" min="0.3" max="2.6" step="0.05" :value="rawParams.mass" @input="onParam('mass', $event)" />
              <small>质量越大惯性越强、响应越舒缓</small>
            </label>
          </div>
          <div class="param-actions">
            <div class="param-readout">
              <span>阻尼比 ζ <b>{{ resolved.zeta.toFixed(2) }}</b> {{ resolved.zeta < 0.999 ? '（欠阻尼 · 有回弹）' : '（临界 / 过阻尼 · 无过冲）' }}</span>
              <span>临界阻尼 2√(km) = <b>{{ resolved.critical.toFixed(1) }}</b> · 固有周期 ≈ <b>{{ resolved.durationHint }}ms</b></span>
            </div>
            <button type="button" class="link-btn" @click="resetPresetParams()">恢复该预设默认参数</button>
          </div>
        </div>

        <div class="spring-lab">
          <div class="spring-curve">
            <svg viewBox="0 0 300 100" preserveAspectRatio="none" aria-hidden="true">
              <line x1="0" :y1="curvePath.targetY" x2="300" :y2="curvePath.targetY" class="sc-target" />
              <line x1="0" y1="86" x2="300" y2="86" class="sc-base" />
              <path :d="curvePath.d" class="sc-line" />
            </svg>
            <div class="sc-legend">
              <span><i class="dot"></i>位移 x(t)</span>
              <span><i class="dash"></i>目标位 1.0</span>
              <em>{{ SPRING_PRESETS[motion.preset].label }} · k={{ Math.round(rawParams.stiffness) }} c={{ Math.round(rawParams.damping) }} m={{ rawParams.mass.toFixed(2) }}</em>
            </div>
          </div>
          <div class="spring-try">
            <div class="spring-rail">
              <span class="rail-line"></span>
              <span class="rail-dot" :style="{ '--p': clamp(springPos, -0.35, 1.35) }"></span>
            </div>
            <button type="button" class="btn ghost sm" @click="fireSpringDot"><Icon name="play" :size="13" /> 试放弹簧</button>
          </div>
        </div>

        <div class="mb-quick">
          <button type="button" class="chip-btn" :class="{ on: motion.theme === 'dark' }" @click="toggleTheme">
            <Icon :name="motion.theme === 'dark' ? 'sun' : 'moon'" :size="14" anim="replace" />
            当前：{{ motion.theme === 'dark' ? '深色主题' : '浅色主题' }} · 点击切换
          </button>
          <button type="button" class="chip-btn" :class="{ on: motion.parallax }" @click="motion.parallax = !motion.parallax">
            <Icon name="layers" :size="14" /> 视差分层{{ motion.parallax ? '开启' : '关闭' }}
          </button>
          <span class="mb-persist"><Icon name="shield" :size="13" />设置已自动保存到 localStorage</span>
        </div>
      </section>

    </div>

    <div class="system-lower">
      <div class="panel health-panel" v-spring-reveal="{ y: 16, delay: 100 }">
        <div class="panel-head">
          <div>
            <h3>微服务运行拓扑</h3>
            <p>统一网关 agri-gateway:8080 转发 9 个业务微服务，注册中心 Nacos 127.0.0.1:8848。</p>
          </div>
          <span class="panel-chip">{{ upCount }} / {{ serviceList.length }} 在线{{ health.roundTripMs ? ` · 往返 ${health.roundTripMs}ms` : '' }}</span>
        </div>
        <div class="svc-grid">
          <div v-for="(s, i) in serviceList" :key="s.name" class="svc-card" :class="{ down: health.checked && !s.up }" v-spring-reveal="{ delay: i * 35, y: 10, scale: 0.99 }">
            <div class="svc-top">
              <span class="svc-dot" :class="{ on: !health.checked || s.up }"><i></i></span>
              <b>{{ s.name }}</b>
              <em>{{ health.checked ? (s.up ? 'UP' : 'DOWN') : '…' }}</em>
            </div>
            <div class="svc-bottom">
              <span>{{ s.label }}</span>
              <span class="svc-ms">{{ health.checked ? `${s.ms} ms` : '探测中' }}</span>
            </div>
            <span class="svc-bar" aria-hidden="true"><i :style="{ width: `${health.checked ? Math.min(100, Math.max(4, (s.ms / 300) * 100)) : 8}%` }"></i></span>
          </div>
        </div>
        <div class="svc-base">
          <span><Icon name="compass" :size="13" /> agri-gateway · 127.0.0.1:8080</span>
          <span><Icon name="cpu" :size="13" /> Nacos 2.4.3 · 127.0.0.1:8848</span>
          <span><Icon name="shield" :size="13" /> MySQL 8 · smart_agri</span>
          <button type="button" class="link-btn" @click="checkHealth"><Icon name="refresh" :size="12" /> 重新巡检</button>
        </div>
      </div>

      <div class="panel tasklog-panel" v-spring-reveal="{ y: 16, delay: 150 }">
        <div class="panel-head">
          <div>
            <h3>同源任务追踪</h3>
            <p>本会话内所有微服务任务均可回到来源页面，记录包含 traceId 与阶段链路。</p>
          </div>
          <button v-if="taskState.tasks.length" type="button" class="link-btn" @click="clearFinished">清除已完成</button>
        </div>
        <div class="tasklog-list">
          <button
            v-for="t in taskState.tasks"
            :key="t.id"
            type="button"
            class="tasklog-item"
            :class="[`is-${t.status}`, `tone-${t.tone}`, { 'is-clickable': !!t.route }]"
            @click="openTask(t)"
          >
            <span class="tl-ico"><Icon :name="t.status === 'error' ? 'warning' : t.kind === 'assessment' ? 'spark' : t.kind === 'report' ? 'download' : 'activity'" :size="14" :anim="t.status === 'running' ? '' : 'pulse'" :active="t.status !== 'running'" /></span>
            <div class="tl-main">
              <div class="tl-top"><b>{{ t.title }}</b><em>{{ t.status === 'running' ? `${Math.round(t.progress)}%` : t.status === 'done' ? `${(t.duration / 1000).toFixed(1)}s` : '失败' }}</em></div>
              <small>{{ t.service }} · trace {{ t.traceId }} · {{ fmtDate(new Date(t.createdAt).toISOString()) }}</small>
            </div>
            <VariableProgress :value="t.status === 'running' ? t.progress : t.status === 'error' ? 80 : 100" :stage="t.status === 'running' ? 'running' : t.status === 'error' ? 'error' : t.tone === 'warn' ? 'warn' : 'complete'" :segments="14" :height="4" class="tl-progress" />
            <Icon v-if="t.route" name="arrow-up-right" :size="13" class="tl-jump" />
          </button>
          <div v-if="!taskState.tasks.length" class="empty-state small">
            <Icon name="history" :size="22" />
            <p>暂无会话任务。可在任意页面发起同步 / 评估 / 导出操作生成记录。</p>
          </div>
        </div>
      </div>
    </div>

  </section>
</template>
