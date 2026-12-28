/**
 * DawnUI Rubber-band 手势关闭（着陆页浮动面板专用）
 * - 向下拖拽跟手，向上越界时产生橡皮筋阻尼（最多 -18px 提示可取消）
 * - 松手未达距离/速度阈值 → 弹簧回位；达到阈值 → 触发关闭回调
 * - 与 DismissPanel 使用同一套物理参数（createManagedSpring），保证全站手感一致
 */
import { computed, onBeforeUnmount, reactive } from 'vue';
import { createManagedSpring } from '../motion/manager';
import { clamp } from '../motion/spring';

/**
 * @param {() => void} onClose 关闭回调
 * @param {object} [opt]
 * @param {number} [opt.threshold] 关闭阈值（占总高度比例）
 */
export function useGestureDismiss(onClose, opt = {}) {
  const threshold = opt.threshold ?? 0.24;
  const state = reactive({ offset: 0, dragging: false });
  let drag = null;
  let spring = null;
  let total = 1;

  const progress = computed(() => clamp(Math.max(0, state.offset) / total, 0, 1));

  function onDown(e) {
    if (e.pointerType === 'mouse' && e.button !== 0) return;
    if (e.target.closest('button, input, textarea, select, a, [data-no-dismiss]')) return;
    total = Math.max(180, e.currentTarget.getBoundingClientRect().height || 1);
    drag = {
      id: e.pointerId,
      startY: e.clientY,
      lastOffset: 0,
      lastT: performance.now(),
      velocity: 0,
      started: false
    };
  }

  function onMove(e) {
    if (!drag || e.pointerId !== drag.id) return;
    const dy = e.clientY - drag.startY;
    if (!drag.started) {
      if (Math.abs(dy) < 6) return;
      drag.started = true;
      state.dragging = true;
      if (spring) {
        spring.destroy();
        spring = null;
      }
      try {
        e.currentTarget.setPointerCapture(e.pointerId);
      } catch (err) {
        /* 指针捕获失败时依旧允许拖拽 */
      }
    }
    e.preventDefault();
    const offset = dy < 0 ? Math.max(-18, dy * 0.16) : Math.min(total * 1.06, dy);
    const now = performance.now();
    const dt = Math.max(8, now - drag.lastT);
    drag.velocity = (offset - drag.lastOffset) / dt;
    drag.lastOffset = offset;
    drag.lastT = now;
    state.offset = offset;
  }

  function settle() {
    if (spring) spring.destroy();
    spring = createManagedSpring({
      from: state.offset,
      to: 0,
      preset: 'bouncy',
      onUpdate: (v) => {
        state.offset = v;
      }
    });
  }

  function onUp(e) {
    if (!drag || (e && e.pointerId !== drag.id)) return;
    const info = drag;
    drag = null;
    if (!info.started) return;
    state.dragging = false;
    if (progress.value > threshold || info.velocity > 0.55) {
      if (spring) spring.destroy();
      spring = null;
      onClose();
      state.offset = 0;
      return;
    }
    settle();
  }

  function reset() {
    if (spring) spring.destroy();
    spring = null;
    drag = null;
    state.dragging = false;
    state.offset = 0;
  }

  onBeforeUnmount(() => {
    if (spring) spring.destroy();
  });

  return { offset: computed(() => state.offset), progress, dragging: computed(() => state.dragging), onDown, onMove, onUp, reset };
}
