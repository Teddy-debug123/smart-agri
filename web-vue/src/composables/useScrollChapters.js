/**
 * DawnUI Landing Scroll Chapters —— 阈值触发式章节动画引擎
 *
 * 与旧的「滚动 = 翻页」不同：着陆页回归自然长滚动，章节不再随滚动条逐帧推拉，
 * 而是当该章节进入视口约三分之一高度时一次性触发播放（CSS 动画 + 弹簧推演 --p），
 * 离开视口后复位，回滚再次进入即重播。滚动本身只负责激活与章节高亮，不再决定动画进度。
 *
 * 实现要点：
 * - 不做 wheel 劫持、不锁滚动，触控板 / 鼠标滚轮 / 触屏手感与浏览器一致
 * - 每章只写 CSS 变量 --p 与三个状态类（is-on / is-live / is-in），不触发 Vue 重渲染
 * - 系统开启「减少动态效果」时直接落位为最终态，隐藏进度条与导轨
 */
import { onBeforeUnmount, onMounted, ref, watch } from 'vue';
import { createManagedSpring, isReduced, motion } from '../motion/manager';
import { clamp } from '../motion/spring';

/**
 * @param {number} count 章节数量
 * @returns 引擎状态与跳章方法
 */
export function useScrollChapters(count) {
  /** 当前高亮章节 */
  const index = ref(0);
  /** 全文滚动进度 0~1，供顶部进度条使用 */
  const ratio = ref(0);
  /** 静态降级（减少动态效果） */
  const staticMode = ref(isReduced());

  const els = [];
  const springs = new Map();
  const played = new Array(count).fill(false);
  let raf = 0;
  let mounted = false;

  function registerEl(el, i) {
    if (!el) return;
    els[i] = el;
    el.style.setProperty('--p', '0');
  }

  /** 触发一章：挂上展示类，并用弹簧把 --p 从 0 推到 1，让内部图形依次生长 */
  function play(i) {
    const el = els[i];
    if (!el || played[i]) return;
    played[i] = true;
    el.classList.add('is-on', 'is-live', 'is-in');
    const prev = springs.get(i);
    if (prev) prev.destroy();
    if (staticMode.value) {
      el.style.setProperty('--p', '1');
      return;
    }
    const spring = createManagedSpring({
      from: 0,
      to: 1,
      preset: 'smooth',
      onUpdate: (v) => el.style.setProperty('--p', v.toFixed(4))
    });
    springs.set(i, spring);
  }

  /** 复位一章：动画归零，便于回滚后重播 */
  function reset(i) {
    const el = els[i];
    if (!el) return;
    played[i] = false;
    const spring = springs.get(i);
    if (spring) {
      spring.destroy();
      springs.delete(i);
    }
    el.style.setProperty('--p', '0');
    el.classList.remove('is-on', 'is-live', 'is-in');
  }

  function paintStatic() {
    for (let i = 0; i < count; i++) {
      const el = els[i];
      if (!el) continue;
      el.style.setProperty('--p', '1');
      el.classList.add('is-on', 'is-live', 'is-in');
      played[i] = true;
    }
    index.value = 0;
    ratio.value = 0;
  }

  /** 逐帧（滚动驱动）计算：章节可见比例 → 是否触发 / 复位；同时更新高亮章节与全局进度 */
  function evaluate() {
    raf = 0;
    if (!mounted) return;
    const vh = window.innerHeight || 800;

    if (!staticMode.value) {
      for (let i = 0; i < count; i++) {
        const el = els[i];
        if (!el) continue;
        const rect = el.getBoundingClientRect();
        const visible = Math.min(rect.bottom, vh) - Math.max(rect.top, 0);
        // 触发线：章节露出约三分之一屏即播放；滞回：几乎完全离屏才复位
        const trigger = Math.min(vh * 0.32, rect.height * 0.34);
        if (!played[i] && visible >= trigger) play(i);
        else if (played[i] && visible <= vh * 0.06) reset(i);
      }
    }

    const y = window.scrollY || document.documentElement.scrollTop || 0;
    const max = Math.max(1, document.documentElement.scrollHeight - vh);
    ratio.value = clamp(y / max, 0, 1);

    // 高亮：取章节中心离视口中心最近的一章
    let best = 0;
    let bestDist = Infinity;
    for (let i = 0; i < count; i++) {
      const el = els[i];
      if (!el) continue;
      const rect = el.getBoundingClientRect();
      const dist = Math.abs(rect.top + rect.height / 2 - vh / 2);
      if (dist < bestDist) {
        bestDist = dist;
        best = i;
      }
    }
    index.value = best;
  }

  function schedule() {
    if (raf) return;
    raf = requestAnimationFrame(evaluate);
  }

  /** 章节跳转：交给浏览器原生平滑滚动，不接管滚动条 */
  function goTo(i) {
    const target = clamp(Math.round(i), 0, count - 1);
    const el = els[target];
    if (!el) return;
    el.scrollIntoView({ behavior: staticMode.value || !motion.enabled ? 'auto' : 'smooth', block: 'start' });
  }

  const next = () => goTo(index.value + 1);
  const prev = () => goTo(index.value - 1);

  function onResize() {
    schedule();
  }

  function syncMode() {
    const reduced = isReduced();
    if (reduced === staticMode.value) return;
    staticMode.value = reduced;
    if (reduced) paintStatic();
    else {
      for (let i = 0; i < count; i++) reset(i);
      schedule();
    }
  }

  watch(() => [motion.enabled, motion.intensity], syncMode);

  onMounted(() => {
    mounted = true;
    if (staticMode.value) paintStatic();
    evaluate();
    window.addEventListener('scroll', schedule, { passive: true });
    window.addEventListener('resize', onResize);
  });

  onBeforeUnmount(() => {
    mounted = false;
    cancelAnimationFrame(raf);
    springs.forEach((s) => s.destroy());
    springs.clear();
    window.removeEventListener('scroll', schedule);
    window.removeEventListener('resize', onResize);
  });

  return {
    index,
    ratio,
    staticMode,
    registerEl,
    goTo,
    next,
    prev,
    schedule
  };
}