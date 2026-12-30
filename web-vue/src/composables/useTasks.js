/**
 * 全局任务与胶囊通知总线
 * 所有微服务的异步计算（评估、拉取、巡检、导出、下单等）都通过这里生成同源任务，
 * 由导航栏的灵动岛胶囊统一 Morph 展开 / 收起，并在完成时触发粒子反馈。
 */
import { reactive, computed } from 'vue';
import { clamp } from '../motion/spring';
import { burstFrom } from '../motion/particles';

export const taskState = reactive({
  tasks: [],
  expanded: false,
  notice: null,
  seq: 0,
  holdOpen: false,
  hovered: false
});

let anchorEl = null;
const timers = new Map();
const watchdogs = new Map();
let collapseTimer = 0;
let noticeTimer = 0;

export function setIslandAnchor(el) {
  anchorEl = el;
}

function fireBurst(kind) {
  const visualKind = kind === 'error' || kind === 'warn' ? 'warn' : 'success';
  burstFrom(anchorEl, visualKind, 0.9);
}

function stepsTemplate(meta) {
  if (meta.steps?.length) return meta.steps;
  const svc = meta.service || 'agri-gateway';
  switch (meta.kind) {
    case 'assessment':
      return ['agri-resource · 聚合资源基线', 'agri-suitability · 维度评分与区划', 'agri-resource · 回写适宜性绑定'];
    case 'alert':
      return ['agri-resource · 拉取最新环境值', 'agri-alert · 阈值比对与告警落库'];
    case 'report':
      return ['agri-resource · 指标聚合', '客户端 · 报表生成与导出'];
    case 'market':
      return ['agri-market · 库存与订单校验', 'agri-market · 订单生成'];
    case 'auth':
      return ['agri-user · 身份校验', 'agri-user · JWT 签发'];
    case 'snapshot':
      return ['agri-resource · 汇总资源基线', 'agri-resource · 固化数据快照'];
    case 'sync':
    default:
      return ['agri-gateway · 路由编排', `${svc} · 数据拉取与校验`];
  }
}

function clearTaskTimer(id) {
  const t = timers.get(id);
  if (t) {
    clearInterval(t);
    timers.delete(id);
  }
  clearTaskWatchdog(id);
}

/** 看门狗：真实请求异常结束但没走 complete/fail 时，避免任务永久挂在“运行中” */
function clearTaskWatchdog(id) {
  const w = watchdogs.get(id);
  if (w) {
    clearTimeout(w);
    watchdogs.delete(id);
  }
}

function advancePhase(task) {
  const len = task.steps.length || 1;
  task.phase = clamp(Math.floor((task.progress / 100) * len), 0, len - 1);
}

function scheduleCollapse(delay = 2100) {
  clearTimeout(collapseTimer);
  collapseTimer = setTimeout(() => {
    if (taskState.tasks.some((t) => t.status === 'running')) return;
    if (taskState.holdOpen) return;
    taskState.expanded = false;
  }, delay);
}

export function startTask(meta = {}) {
  clearTimeout(collapseTimer);
  taskState.holdOpen = false;
  taskState.expanded = true;
  const id = ++taskState.seq;
  const steps = stepsTemplate(meta);
  const task = {
    id,
    title: meta.title || '处理中',
    subtitle: meta.subtitle || '',
    service: meta.service || 'agri-gateway',
    kind: meta.kind || 'sync',
    route: meta.route || null,
    query: meta.query || null,
    traceId: meta.traceId || Math.random().toString(16).slice(2, 10).toUpperCase(),
    status: 'running',
    tone: 'info',
    stage: 'running',
    progress: Math.max(4, meta.progress ?? 8),
    steps,
    phase: 0,
    resultMsg: '',
    error: '',
    createdAt: Date.now(),
    startedAt: performance.now(),
    duration: 0
  };
  advancePhase(task);
  taskState.tasks.unshift(task);
  if (taskState.tasks.length > 8) taskState.tasks.splice(8);

  // 自动推进：真实请求未返回前平滑逼近 88%，避免假进度直接走到 100%
  const timer = setInterval(() => {
    const t = taskState.tasks.find((item) => item.id === id);
    if (!t || t.status !== 'running') return;
    if (t.manual) return;
    const cap = 88;
    if (t.progress < cap) {
      const step = Math.max(0.35, (cap - t.progress) * 0.045);
      t.progress = Math.min(cap, t.progress + step);
      advancePhase(t);
    }
  }, 140);
  timers.set(id, timer);
  const watchdog = setTimeout(() => {
    const t2 = taskState.tasks.find((item) => item.id === id);
    if (t2 && t2.status === 'running') {
      failTask(id, '请求超时，任务已结束（可移除）');
    }
  }, 120000);
  watchdogs.set(id, watchdog);
  return id;
}

/** 手动推进任务进度（真实阶段反馈时使用） */
export function updateTask(id, patch = {}) {
  const t = taskState.tasks.find((x) => x.id === id);
  if (!t || t.status !== 'running') return;
  if (patch.progress !== undefined) {
    t.manual = true;
    t.progress = Math.max(t.progress, clamp(Number(patch.progress), 0, 99));
    advancePhase(t);
  }
  if (patch.stage) t.stage = patch.stage;
  if (patch.subtitle !== undefined) t.subtitle = patch.subtitle;
  if (patch.tone && patch.tone !== 'info') t.tone = patch.tone;
}

export function completeTask(id, meta = {}) {
  const t = taskState.tasks.find((x) => x.id === id);
  if (!t) return;
  clearTaskTimer(id);
  t.status = 'done';
  t.progress = 100;
  t.duration = Math.round(performance.now() - t.startedAt);
  t.tone = meta.tone || t.tone || 'success';
  t.stage = meta.stage || (t.tone === 'warn' ? 'warn' : 'complete');
  t.resultMsg = meta.message || '';
  if (meta.tone === 'warn') t.sublabel = '需关注';
  t.phase = Math.max(0, t.steps.length - 1);
  fireBurst(t.tone);
  scheduleCollapse();
}

export function failTask(id, message = '任务执行失败') {
  const t = taskState.tasks.find((x) => x.id === id);
  if (!t) return;
  clearTaskTimer(id);
  t.status = 'error';
  t.tone = 'error';
  t.stage = 'error';
  t.error = message;
  t.duration = Math.round(performance.now() - t.startedAt);
  fireBurst('error');
  scheduleCollapse(2400);
}

/**
 * 包裹任意异步业务：自动创建任务、结束时落位 / 报错并触发粒子
 * @template T
 * @param {object} meta 任务元信息
 * @param {(ctl:{update:(p:number, extra?:object)=>void, id:number}) => Promise<T>} work
 * @returns {Promise<T>}
 */
export async function trackTask(meta, work) {
  const id = startTask(meta);
  try {
    const result = await work({
      id,
      update: (progress, extra = {}) => updateTask(id, { progress, ...extra })
    });
    const tone = typeof meta.tone === 'function' ? meta.tone(result) : meta.tone || 'success';
    const message = typeof meta.completeMessage === 'function' ? meta.completeMessage(result) : meta.completeMessage || '';
    completeTask(id, { tone, message, stage: tone === 'warn' ? 'warn' : undefined });
    return result;
  } catch (e) {
    failTask(id, e?.message || String(e));
    throw e;
  }
}

/** 轻量胶囊通知（替代旧版右下角 toast） */export function notify(message, kind = 'success', meta = {}) {
  const item = {
    id: ++taskState.seq,
    message,
    kind,
    route: meta.route || null,
    time: Date.now()
  };
  taskState.notice = item;
  fireBurst(kind === 'error' ? 'warn' : kind);
  clearTimeout(noticeTimer);
  noticeTimer = setTimeout(() => {
    if (taskState.notice?.id === item.id) taskState.notice = null;
  }, 3600);
}

export function toggleIsland() {
  taskState.expanded = !taskState.expanded;
  taskState.holdOpen = taskState.expanded;
  if (taskState.expanded) clearTimeout(collapseTimer);
}

export function openIsland() {
  taskState.expanded = true;
  taskState.holdOpen = true;
  clearTimeout(collapseTimer);
}

export function closeIsland() {
  taskState.expanded = false;
  taskState.holdOpen = false;
}

export function clearFinished() {
  taskState.tasks = taskState.tasks.filter((t) => t.status === 'running');
  if (!taskState.tasks.length) closeIsland();
}

/** 手动移除单条任务（运行中的任务会先停掉计时器与看门狗再移除） */
export function removeTask(id) {
  clearTaskTimer(id);
  taskState.tasks = taskState.tasks.filter((t) => t.id !== id);
  scheduleCollapse(600);
}

/** 清空全部任务记录（含仍在“运行中”的僵尸任务） */
export function clearAllTasks() {
  taskState.tasks.forEach((t) => clearTaskTimer(t.id));
  taskState.tasks = [];
  taskState.notice = null;
  scheduleCollapse(600);
}

export function removeNotice() {
  taskState.notice = null;
}

export const runningTasks = computed(() => taskState.tasks.filter((t) => t.status === 'running'));
export const latestFinished = computed(() => taskState.tasks.find((t) => t.status !== 'running'));

/** 胶囊收缩态文案与色值 */
export const capsuleSummary = computed(() => {
  const running = runningTasks.value;
  if (running.length) {
    return {
      mode: 'running',
      text: running.length === 1 ? `${running[0].title} · ${Math.round(running[0].progress)}%` : `${running.length} 项微服务任务进行中`,
      tone: 'running'
    };
  }
  if (taskState.notice) {
    const kind = taskState.notice.kind;
    return {
      mode: 'notice',
      text: taskState.notice.message,
      tone: kind === 'error' || kind === 'warn' ? 'warn' : 'success'
    };
  }
  return { mode: 'idle', text: '任务中心', tone: 'idle' };
});
