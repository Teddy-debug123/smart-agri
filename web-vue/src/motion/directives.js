/**
 * 动效指令集
 * - v-spring-reveal：卡片 / 面板 / 列表条目以弹簧物理入场
 * - v-spring-hover：卡片悬浮的位移 / 缩放同样由弹簧驱动，可中断
 * - v-morph-target：注册同源 Morph 转场落点
 */
import { createManagedSpring, isReduced, intensityScale } from './manager';
import { registerMorphTarget, unregisterMorphTarget } from './morph';
import { clamp, lerp } from './spring';

const transformStates = new WeakMap();

function getRecord(el) {
  let rec = transformStates.get(el);
  if (!rec) {
    rec = { parts: {}, opacity: null };
    transformStates.set(el, rec);
  }
  return rec;
}

function setPart(el, part, values) {
  const rec = getRecord(el);
  rec.parts[part] = { tx: 0, ty: 0, sx: 1, sy: 1, rot: 0, ...values };
  applyTransform(el);
}

function clearPart(el, part) {
  const rec = transformStates.get(el);
  if (!rec) return;
  delete rec.parts[part];
  applyTransform(el);
}

function applyTransform(el) {
  const rec = transformStates.get(el);
  if (!rec) return;
  let tx = 0;
  let ty = 0;
  let sx = 1;
  let sy = 1;
  let rot = 0;
  let has = false;
  Object.values(rec.parts).forEach((p) => {
    has = true;
    tx += p.tx || 0;
    ty += p.ty || 0;
    sx *= p.sx ?? 1;
    sy *= p.sy ?? 1;
    rot += p.rot || 0;
  });
  if (!has) {
    el.style.transform = '';
    el.style.willChange = '';
    return;
  }
  const neutral =
    Math.abs(tx) < 0.01 && Math.abs(ty) < 0.01 && Math.abs(sx - 1) < 0.001 && Math.abs(sy - 1) < 0.001 && Math.abs(rot) < 0.01;
  if (neutral) {
    el.style.transform = '';
    el.style.willChange = '';
  } else {
    el.style.transform = `translate3d(${tx.toFixed(2)}px, ${ty.toFixed(2)}px, 0) rotate(${rot.toFixed(3)}deg) scale(${sx.toFixed(4)}, ${sy.toFixed(4)})`;
    el.style.willChange = 'transform';
  }
}

/* ---------------- v-spring-reveal ---------------- */
const revealCleanup = new WeakMap();

function startReveal(el, raw) {
  const opt = typeof raw === 'object' && raw !== null ? raw : { delay: Number(raw) || 0 };
  const delay = opt.delay ?? 0;
  const dist = opt.y ?? 16;
  const dx = opt.x ?? 0;
  const scaleFrom = opt.scale ?? 0.975;
  const rotFrom = opt.rotate ?? 0;

  if (!motionAvailable()) {
    el.style.opacity = '';
    return;
  }
  const amp = 0.35 + 0.65 * intensityScale();
  const rec = getRecord(el);
  rec.opacity = 0;
  el.style.opacity = '0';
  setPart(el, 'reveal', { tx: dx * amp, ty: dist * amp, sx: 1 + (scaleFrom - 1) * amp, sy: 1 + (scaleFrom - 1) * amp, rot: rotFrom * amp });

  let stopped = false;
  let spring = null;
  let delayTimer = 0;
  let io = null;

  const run = () => {
    if (stopped) return;
    delayTimer = setTimeout(() => {
      if (stopped) return;
      spring = createManagedSpring({
        from: 0,
        to: 1,
        preset: opt.preset,
        onUpdate: (p) => {
          const k = 1 - p;
          setPart(el, 'reveal', {
            tx: dx * amp * k,
            ty: dist * amp * k,
            sx: 1 + (scaleFrom - 1) * amp * k,
            sy: 1 + (scaleFrom - 1) * amp * k,
            rot: rotFrom * amp * k
          });
          el.style.opacity = String(clamp(p * 1.18, 0, 1));
        },
        onComplete: () => {
          clearPart(el, 'reveal');
          el.style.opacity = '';
          rec.opacity = 1;
        }
      });
    }, Math.max(0, delay));
  };

  if ('IntersectionObserver' in window) {
    io = new IntersectionObserver(
      (entries) => {
        if (entries.some((e) => e.isIntersecting)) {
          io.disconnect();
          io = null;
          run();
        }
      },
      { threshold: opt.threshold ?? 0.08, rootMargin: '0px 0px -4% 0px' }
    );
    io.observe(el);
  } else {
    run();
  }

  const cleanup = () => {
    stopped = true;
    clearTimeout(delayTimer);
    if (io) io.disconnect();
    if (spring) spring.destroy();
  };
  revealCleanup.set(el, cleanup);
}

function motionAvailable() {
  if (typeof document === 'undefined') return false;
  const mode = document.documentElement.dataset.motion;
  return mode !== 'off';
}

export const vSpringReveal = {
  mounted(el, binding) {
    if (isReduced()) {
      // 降低动效强度时仍保留极轻微的弹簧落位，但幅度明显收敛
    }
    startReveal(el, binding.value);
  },
  unmounted(el) {
    const fn = revealCleanup.get(el);
    if (fn) fn();
    revealCleanup.delete(el);
    transformStates.delete(el);
  }
};

/* ---------------- v-spring-hover ---------------- */
const hoverCleanup = new WeakMap();

export const vSpringHover = {
  mounted(el, binding) {
    const optFromBinding = () => {
      const b = typeof binding.value === 'object' && binding.value !== null ? binding.value : {};
      return { scale: b.scale ?? (typeof binding.value === 'number' ? binding.value : 1.012), y: b.y ?? -3, x: b.x ?? 0, rotate: b.rotate ?? 0 };
    };
    let spring = null;
    let active = false;

    const ensure = () => {
      if (!motionAvailable()) return null;
      if (!spring) {
        spring = createManagedSpring({
          from: 0,
          to: 0,
          onUpdate: (p) => {
            const k = intensityScale();
            const opt = optFromBinding();
            setPart(el, 'hover', {
              tx: opt.x * p * k,
              ty: opt.y * p * k,
              sx: 1 + (opt.scale - 1) * p * k,
              sy: 1 + (opt.scale - 1) * p * k,
              rot: opt.rotate * p * k
            });
          }
        });
      }
      return spring;
    };

    const enter = (e) => {
      if (e.pointerType === 'touch') return;
      if (!motionAvailable()) return;
      active = true;
      const s = ensure();
      if (s) s.setTarget(1);
    };
    const leave = () => {
      if (!active) return;
      active = false;
      if (!spring) return;
      if (!motionAvailable()) {
        spring.setTarget(0, { immediate: true });
        clearPart(el, 'hover');
        return;
      }
      spring.setTarget(0);
    };

    el.addEventListener('pointerenter', enter);
    el.addEventListener('pointerleave', leave);
    hoverCleanup.set(el, () => {
      el.removeEventListener('pointerenter', enter);
      el.removeEventListener('pointerleave', leave);
      if (spring) spring.destroy();
      clearPart(el, 'hover');
    });
  },
  unmounted(el) {
    const fn = hoverCleanup.get(el);
    if (fn) fn();
    hoverCleanup.delete(el);
  }
};

/* ---------------- v-morph-target ---------------- */
export const vMorphTarget = {
  mounted(el, binding) {
    const key = typeof binding.value === 'object' && binding.value !== null ? binding.value.key : binding.value;
    if (key) registerMorphTarget(key, el);
    el.__morphKey = key;
  },
  updated(el, binding) {
    const key = typeof binding.value === 'object' && binding.value !== null ? binding.value.key : binding.value;
    if (key && key !== el.__morphKey) {
      if (el.__morphKey) unregisterMorphTarget(el);
      el.__morphKey = key;
      registerMorphTarget(key, el);
    }
  },
  unmounted(el) {
    unregisterMorphTarget(el);
    delete el.__morphKey;
  }
};

export { clamp, lerp };
