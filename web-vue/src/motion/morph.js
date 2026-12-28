/**
 * 同源连续卡片缩放转场（Shared-element Morph）
 * 跨微服务页面跳转时记录来源卡片矩形，目标页面通过 v-morph-target 注册落点，
 * 由 MorphOverlay 用同一个弹簧进度把来源卡片形变到目标容器，保持视觉连续性。
 */
import { reactive } from 'vue';
import { useRouter } from 'vue-router';
import { motion } from './manager';

export const morphState = reactive({
  active: false,
  key: null,
  from: null,
  to: null,
  targetEl: null,
  title: '',
  meta: '',
  tone: 'green',
  icon: 'farm',
  phase: 'idle', // idle | wait | morph | fade
  progress: 0
});

let savedTargetStyle = null;
let waitTimer = 0;
let waitGuard = 0;

function restoreTarget() {
  if (morphState.targetEl && savedTargetStyle) {
    const el = morphState.targetEl;
    el.style.opacity = savedTargetStyle.opacity;
    el.style.transition = savedTargetStyle.transition;
    savedTargetStyle = null;
  }
}

function snapshotRect(el) {
  if (!el || !el.getBoundingClientRect) return null;
  const r = el.getBoundingClientRect();
  if (!r.width && !r.height) return null;
  return { x: r.left, y: r.top, w: r.width, h: r.height };
}

/** 开始一次同源转场（由 useMorph 调用） */
export function beginMorph({ el, key, title = '', meta = '', tone = 'green', icon = 'farm', to, router }) {
  const from = snapshotRect(el);
  if (!from || !key || !motion.enabled) {
    router.push(to);
    return false;
  }
  restoreTarget();
  clearTimeout(waitTimer);
  Object.assign(morphState, {
    active: true,
    key,
    from,
    to: null,
    targetEl: null,
    title,
    meta,
    tone,
    icon,
    phase: 'wait',
    progress: 0
  });

  // 路由已到达但目标未注册（例如空态），0.9s 后让浮层淡出
  waitTimer = setTimeout(() => {
    if (morphState.active && morphState.phase === 'wait') morphState.phase = 'fade';
  }, 900);

  router.push(to).catch(() => {});
  return true;
}

/** 目标组件挂载后注册落点（由 v-morph-target 指令调用） */
export function registerMorphTarget(key, el) {
  if (!morphState.active || morphState.key !== key || !el) return;
  const rect = snapshotRect(el);
  if (!rect) return;
  if (morphState.targetEl && morphState.targetEl !== el) restoreTarget();
  clearTimeout(waitTimer);
  morphState.targetEl = el;
  savedTargetStyle = { opacity: el.style.opacity, transition: el.style.transition };
  el.style.transition = 'opacity 0.18s ease';
  el.style.opacity = '0';
  morphState.to = rect;
  morphState.phase = 'morph';
  morphState.progress = 0;

  // 双帧保险：等布局稳定后再取一次目标矩形
  cancelAnimationFrame(waitGuard);
  waitGuard = requestAnimationFrame(() => {
    if (morphState.active && morphState.targetEl === el) {
      const next = snapshotRect(el);
      if (next) morphState.to = next;
    }
  });
}

export function unregisterMorphTarget(el) {
  if (morphState.targetEl === el) {
    if (morphState.active && (morphState.phase === 'morph' || morphState.phase === 'wait')) {
      clearTimeout(waitTimer);
      morphState.phase = 'fade';
    }
    restoreTarget();
    morphState.targetEl = null;
  }
}

/** 转场结束：恢复目标真实内容并关闭浮层 */
export function finishMorph() {
  const el = morphState.targetEl;
  restoreTarget();
  clearTimeout(waitTimer);
  cancelAnimationFrame(waitGuard);
  Object.assign(morphState, {
    active: false,
    key: null,
    from: null,
    to: null,
    targetEl: null,
    phase: 'idle',
    progress: 0
  });
  // 目标内容淡入
  if (el) {
    el.style.transition = 'opacity 0.22s ease';
    el.style.opacity = '0';
    requestAnimationFrame(() => {
      el.style.opacity = '1';
      setTimeout(() => {
        if (!morphState.active) el.style.opacity = '';
        el.style.transition = '';
      }, 260);
    });
  }
}

/** 供视图使用：go(to, { el, key, title, meta, tone, icon }) */
export function useMorph() {
  const router = useRouter();
  function go(to, opts = {}) {
    return beginMorph({ ...opts, to, router });
  }
  return { go };
}
