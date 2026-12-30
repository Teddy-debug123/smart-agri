<script setup>
/**
 * 灵动岛胶囊 Morph 拓扑变形任务中心
 * 收起时是导航栏锚点上的胶囊；点击 / 新任务触发时由同一个弹簧进度形变为进度面板，
 * 承载所有微服务的异步任务与轻提示，完成后自动收缩回胶囊。
 */
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue';
import { useRouter } from 'vue-router';
import Icon from './Icon.vue';
import VariableProgress from './VariableProgress.vue';
import {
  taskState,
  toggleIsland,
  closeIsland,
  clearFinished,
  removeTask,
  clearAllTasks,
  removeNotice,
  runningTasks,
  capsuleSummary,
  setIslandAnchor
} from '../composables/useTasks';
import { createManagedSpring } from '../motion/manager';
import { clamp, lerp } from '../motion/spring';

const router = useRouter();
const slotRef = ref(null);
const shellRef = ref(null);
const slotRect = ref({ x: 0, y: 10, w: 236, h: 38 });
const expandedH = ref(300);
const morph = ref(0); // 0 胶囊 → 1 面板，由弹簧驱动
let pSpring = null;
let hSpring = null;
let ro = null;

const KIND_ICON = {
  assessment: 'spark',
  alert: 'alert',
  report: 'download',
  market: 'market',
  auth: 'user',
  snapshot: 'layers',
  sync: 'refresh'
};

function kindIcon(t) {
  return KIND_ICON[t.kind] || 'activity';
}

const running = runningTasks;
const summary = capsuleSummary;

const doneCount = computed(() => taskState.tasks.filter((t) => t.status !== 'running').length);
const visibleTasks = computed(() => taskState.tasks.slice(0, 3));
const hasNotice = computed(() => !!taskState.notice);

const targetHeight = computed(() => {
  const rows = visibleTasks.value.length;
  let h = 64 + rows * 94;
  if (hasNotice.value) h += 44;
  h += 36; // footer
  return clamp(h, 180, 468);
});

const expandedRect = computed(() => {
  const vw = typeof window !== 'undefined' ? window.innerWidth : 1440;
  const width = Math.min(432, vw - 24);
  const right = Math.max(12, slotRect.value.x + slotRect.value.w);
  return {
    x: Math.max(12, Math.min(right, vw - 12) - width),
    y: 10,
    w: width,
    h: expandedH.value
  };
});

const shellStyle = computed(() => {
  const p = clamp(morph.value, 0, 1);
  const e = 1 - Math.pow(1 - p, 3);
  const a = slotRect.value;
  const b = expandedRect.value;
  const x = lerp(a.x, b.x, e);
  const y = lerp(a.y, b.y, e);
  const w = lerp(a.w, b.w, e);
  const h = lerp(a.h, b.h, e);
  const r = lerp(a.h / 2, 22, e);
  return {
    left: `${x.toFixed(2)}px`,
    top: `${y.toFixed(2)}px`,
    width: `${w.toFixed(2)}px`,
    height: `${h.toFixed(2)}px`,
    borderRadius: `${r.toFixed(2)}px`,
    '--island-p': p.toFixed(3)
  };
});

const pillOpacity = computed(() => clamp(1 - morph.value * 2.4, 0, 1));
const panelOpacity = computed(() => clamp((morph.value - 0.42) * 2.4, 0, 1));

function measureSlot() {
  if (!slotRef.value) return;
  const r = slotRef.value.getBoundingClientRect();
  if (r.width) {
    slotRect.value = { x: r.left, y: r.top, w: r.width, h: r.height };
  }
}

function animateMorph(target) {
  if (pSpring) pSpring.destroy();
  pSpring = createManagedSpring({
    from: morph.value,
    to: target,
    preset: target > 0 ? 'smooth' : 'bouncy',
    onUpdate: (v) => {
      morph.value = v;
    }
  });
}

function animateHeight(target) {
  if (hSpring) hSpring.destroy();
  hSpring = createManagedSpring({
    from: expandedH.value,
    to: target,
    preset: 'smooth',
    onUpdate: (v) => {
      expandedH.value = v;
    }
  });
}

watch(
  () => taskState.expanded,
  (open) => {
    measureSlot();
    if (open) {
      expandedH.value = targetHeight.value;
      animateMorph(1);
      nextTick(measureSlot);
    } else {
      animateMorph(0);
    }
  }
);

watch(
  () => targetHeight.value,
  (h) => {
    if (taskState.expanded && morph.value > 0.5) animateHeight(h);
  }
);

function stepStates(t) {
  const phase = t?.phase ?? 0;
  return (t?.steps || []).map((label, i) => {
    let state = 'pending';
    if (t.status === 'done') state = 'done';
    else if (t.status === 'error') state = i < phase ? 'done' : i === phase ? 'error' : 'pending';
    else state = i < phase ? 'done' : i === phase ? 'active' : 'pending';
    return { label, state };
  });
}

function openTaskRoute(t) {
  const route = t.route;
  if (!route) return;
  closeIsland();
  router.push({ path: route, query: t.query || {} }).catch(() => {});
}

function openNoticeRoute() {
  const route = taskState.notice?.route;
  if (!route) return;
  closeIsland();
  router.push(route).catch(() => {});
}

function onDocPointerDown(e) {
  if (!taskState.expanded) return;
  const shell = shellRef.value;
  const slot = slotRef.value;
  if (shell && shell.contains(e.target)) return;
  if (slot && slot.contains(e.target)) return;
  closeIsland();
}

function onKey(e) {
  if (e.key === 'Escape' && taskState.expanded) closeIsland();
}

let anchorRaf = 0;
function onViewportChange() {
  cancelAnimationFrame(anchorRaf);
  anchorRaf = requestAnimationFrame(measureSlot);
}

onMounted(() => {
  nextTick(() => {
    measureSlot();
    if (slotRef.value) setIslandAnchor(slotRef.value);
    if (window.ResizeObserver && slotRef.value) {
      ro = new ResizeObserver(() => measureSlot());
      ro.observe(slotRef.value);
    }
  });
  window.addEventListener('resize', onViewportChange);
  document.addEventListener('pointerdown', onDocPointerDown, true);
  window.addEventListener('keydown', onKey);
});

onBeforeUnmount(() => {
  cancelAnimationFrame(anchorRaf);
  if (ro) ro.disconnect();
  if (pSpring) pSpring.destroy();
  if (hSpring) hSpring.destroy();
  window.removeEventListener('resize', onViewportChange);
  document.removeEventListener('pointerdown', onDocPointerDown, true);
  window.removeEventListener('keydown', onKey);
});
</script>

<template>
  <!-- 顶栏中的占位锚点 -->
  <div ref="slotRef" class="island-slot" aria-hidden="true"></div>

  <Teleport to="body">
    <div
      ref="shellRef"
      class="island-shell"
      :class="['island-shell', 'tone-' + summary.tone, { 'is-expanded': taskState.expanded, 'is-running': running.length > 0 }]"
      :style="shellStyle"
      role="region"
      :aria-label="taskState.expanded ? '微服务任务中心' : '任务胶囊'"
    >
      <span class="island-edge" aria-hidden="true"></span>

      <!-- 收起的胶囊内容 -->
      <button
        type="button"
        class="island-pill"
        :style="{ opacity: pillOpacity, pointerEvents: morph < 0.35 ? 'auto' : 'none' }"
        :aria-expanded="taskState.expanded"
        :title="summary.text"
        @click="toggleIsland"
      >
        <span class="island-orb" :class="`orb--${summary.tone}`">
          <Icon
            :name="summary.mode === 'running' ? 'refresh' : summary.tone === 'warn' ? 'warning' : summary.tone === 'success' ? 'check' : 'spark'"
            :size="15"
            :anim="summary.mode === 'running' ? '' : summary.tone === 'warn' ? 'wobble' : 'pulse'"
            :active="summary.mode !== 'idle'"
            :trigger="taskState.tasks[0]?.id || 0"
          />
          <i v-if="summary.mode === 'running'" class="orb-spin"></i>
        </span>
        <span class="island-pill-text">{{ summary.text }}</span>
        <span v-if="running.length > 1" class="island-count">{{ running.length }}</span>
        <span class="island-chevron" :class="{ open: taskState.expanded }">
          <Icon name="chevron-down" :size="13" />
        </span>
      </button>

      <!-- 展开的 Morph 面板内容 -->
      <div
        class="island-panel"
        :style="{ opacity: panelOpacity, pointerEvents: morph > 0.55 ? 'auto' : 'none' }"
        :aria-hidden="!taskState.expanded"
      >
        <header class="island-head">
          <div class="island-head-title">
            <span class="island-beacon"><i></i></span>
            <div>
              <b>任务中心</b>
              <small>
                {{ running.length ? `${running.length} 项微服务任务运行中` : doneCount ? '全部任务已完成' : '暂无运行中任务' }}
              </small>
            </div>
          </div>
          <button type="button" class="icon-btn soft island-close" aria-label="收起任务中心" @click="closeIsland">
            <Icon name="chevron-down" :size="15" anim="pulse" hover />
          </button>
        </header>

        <div class="island-list">
          <article
            v-for="t in visibleTasks"
            :key="t.id"
            class="island-task"
            :class="[`is-${t.status}`, `tone-${t.tone}`, { 'is-clickable': !!t.route }]"
            @click="openTaskRoute(t)"
          >
            <div class="task-row">
              <span class="task-ico" :class="`tone-${t.status === 'error' ? 'error' : t.tone}`">
                <Icon
                  :name="t.status === 'error' ? 'warning' : kindIcon(t)"
                  :size="15"
                  :anim="t.status === 'running' ? '' : t.status === 'error' ? 'wobble' : 'pulse'"
                  :active="t.status !== 'running'"
                  :trigger="t.status"
                />
              </span>
              <div class="task-main">
                <div class="task-line">
                  <b>{{ t.title }}</b>
                  <em v-if="t.status === 'running'">{{ Math.round(t.progress) }}%</em>
                  <em v-else-if="t.status === 'done'" class="ok">完成 · {{ (t.duration / 1000).toFixed(1) }}s</em>
                  <em v-else class="bad">失败</em>
                </div>
                <div class="task-sub">
                  <span class="svc-chip">{{ t.service }}</span>
                  <span v-if="t.subtitle">{{ t.subtitle }}</span>
                  <span v-else-if="t.resultMsg">{{ t.resultMsg }}</span>
                </div>
              </div>
              <Icon v-if="t.route" name="arrow-up-right" :size="14" class="task-jump" />
              <button
                type="button"
                class="task-drop"
                title="移除这条任务"
                aria-label="移除这条任务"
                @click.stop="removeTask(t.id)"
              >
                <Icon name="close" :size="11" />
              </button>
            </div>

            <VariableProgress
              :value="t.status === 'running' ? t.progress : t.status === 'error' ? 86 : 100"
              :stage="t.status === 'running' ? 'running' : t.status === 'error' ? 'error' : t.tone === 'warn' ? 'warn' : 'complete'"
              :segments="18"
              :height="6"
            />

            <div v-if="t.status === 'running' || taskState.expanded" class="task-steps">
              <template v-for="(s, si) in stepStates(t)" :key="si">
                <span class="step" :class="`is-${s.state}`">
                  <i></i>{{ s.label }}
                </span>
                <Icon v-if="si < stepStates(t).length - 1" name="chevron-right" :size="11" class="step-arrow" />
              </template>
            </div>
            <div v-if="t.status === 'error' && t.error" class="task-error">{{ t.error }}</div>
          </article>

          <button v-if="taskState.notice" type="button" class="island-notice" :class="`tone-${taskState.notice.kind}`" @click="openNoticeRoute">
            <span class="notice-dot"></span>
            <span class="notice-text">{{ taskState.notice.message }}</span>
            <Icon v-if="taskState.notice.route" name="arrow-right" :size="13" />
            <span v-else class="notice-close" @click.stop="removeNotice">
              <Icon name="close" :size="12" />
            </span>
          </button>

          <div v-if="!visibleTasks.length && !taskState.notice" class="island-empty">
            <Icon name="spark" :size="22" />
            <span>暂无任务，所有微服务运行平稳</span>
          </div>
        </div>

        <footer class="island-foot">
          <span class="foot-meta">同源追踪 · {{ taskState.tasks.length }} 条记录</span>
          <div class="foot-actions">
            <button v-if="doneCount" type="button" class="mini-btn" @click="clearFinished">清除已完成</button>
            <button v-if="taskState.tasks.length" type="button" class="mini-btn" @click="clearAllTasks">清空全部</button>
            <router-link class="mini-btn ghost" to="/system" @click="closeIsland">交互中枢</router-link>
          </div>
        </footer>
      </div>
    </div>
  </Teleport>
</template>
