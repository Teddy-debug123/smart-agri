/**
 * 弹簧物理求解器（质量-阻尼-刚度模型）
 * 所有位移 / 缩放 / 旋转 / 尺寸类过渡均通过该求解器积分得到，不使用固定缓动曲线。
 * 方程：m * a = -k * (x - target) - c * v
 */

export const SPRING_PRESETS = {
  snappy: {
    key: 'snappy',
    label: 'Snappy',
    desc: '利落 · 操作反馈',
    stiffness: 560,
    damping: 40,
    mass: 0.9
  },
  smooth: {
    key: 'smooth',
    label: 'Smooth',
    desc: '克制 · 面板位移',
    stiffness: 240,
    damping: 30,
    mass: 1
  },
  bouncy: {
    key: 'bouncy',
    label: 'Bouncy',
    desc: '弹性 · 卡片入场',
    stiffness: 320,
    damping: 17,
    mass: 1
  }
};

export const clamp = (v, min, max) => Math.min(max, Math.max(min, v));
export const lerp = (a, b, t) => a + (b - a) * t;

/** 把 #rrggbb 转成 [r,g,b] */
export function hexToRgb(hex) {
  const h = (hex || '#000000').replace('#', '');
  const full = h.length === 3 ? h.split('').map((c) => c + c).join('') : h;
  return [parseInt(full.slice(0, 2), 16), parseInt(full.slice(2, 4), 16), parseInt(full.slice(4, 6), 16)];
}

/** 两个色值之间按进度插值，返回 rgb() 字符串 */
export function lerpColor(a, b, t) {
  const ca = hexToRgb(a);
  const cb = hexToRgb(b);
  const k = clamp(t, 0, 1);
  return `rgb(${Math.round(lerp(ca[0], cb[0], k))}, ${Math.round(lerp(ca[1], cb[1], k))}, ${Math.round(lerp(ca[2], cb[2], k))})`;
}

/**
 * 生成 CSS linear() 弹簧序列，用于无法逐帧驱动的属性（如 border-radius / height / 背景）
 * 曲线本身仍由物理积分生成，并保留过冲。
 */
export function springEasing(preset, { stiffness, damping, mass } = {}) {
  const base = SPRING_PRESETS[preset] || SPRING_PRESETS.smooth;
  const k = stiffness ?? base.stiffness;
  const c = damping ?? base.damping;
  const m = mass ?? base.mass;
  let x = 0;
  let v = 0;
  let t = 0;
  const h = 1 / 240;
  const samples = [];
  const maxT = 1.35;
  const stride = 4; // 每 1/60s 采样一次
  let frame = 0;
  let settleT = maxT;

  for (let i = 0; i < Math.ceil(maxT / h); i++) {
    const a = (-k * (x - 1) - c * v) / m;
    v += a * h;
    x += v * h;
    t += h;
    if (frame % stride === 0) {
      // 收敛后保持 1，避免曲线尾部抖动
      samples.push(Number(clamp(x, -0.3, 1.35).toFixed(4)));
      frame = 0;
    }
    frame++;
    if (Math.abs(x - 1) < 0.0015 && Math.abs(v) < 0.02 && settleT === maxT) {
      settleT = Math.min(maxT, t + 0.08);
    }
  }
  const count = Math.max(8, Math.ceil((settleT / maxT) * samples.length));
  const curve = samples.slice(0, count);
  // 把尾段钳到 1，保证终点精确
  for (let i = Math.max(0, count - 4); i < curve.length; i++) curve[i] = 1;
  return `linear(${curve.join(', ')})`;
}

/**
 * 创建一个可中断、可重定向的弹簧动画控制器
 * @param {object} opt
 * @param {number} [opt.from] 初始值
 * @param {number} [opt.to] 目标值
 * @param {number} [opt.stiffness]
 * @param {number} [opt.damping]
 * @param {number} [opt.mass]
 * @param {number} [opt.velocity] 初始速度，用于中断后速度继承
 * @param {(v:number, velocity:number)=>void} [opt.onUpdate]
 * @param {()=>void} [opt.onComplete]
 * @param {boolean} [opt.immediate] 立即落位（关闭动效时）
 */
export function createSpring(opt = {}) {
  const stiffness = opt.stiffness ?? SPRING_PRESETS.smooth.stiffness;
  const damping = opt.damping ?? SPRING_PRESETS.smooth.damping;
  const mass = Math.max(0.1, opt.mass ?? SPRING_PRESETS.smooth.mass);
  const restDelta = opt.restDelta ?? 0.0012;
  const restSpeed = opt.restSpeed ?? 0.015;

  let x = opt.from ?? 0;
  let v = opt.velocity ?? 0;
  let target = opt.to ?? x;
  let raf = 0;
  let running = false;
  let last = 0;
  let destroyed = false;

  function emit() {
    if (opt.onUpdate) opt.onUpdate(x, v);
  }

  function finish() {
    running = false;
    raf = 0;
    x = target;
    v = 0;
    emit();
    if (opt.onComplete) opt.onComplete();
  }

  function tick(now) {
    if (!running || destroyed) return;
    let dt = (now - last) / 1000;
    last = now;
    if (!Number.isFinite(dt) || dt <= 0) dt = 1 / 60;
    dt = Math.min(dt, 0.048); // 切后台再回来时防止弹跳
    const sub = Math.max(1, Math.ceil(dt / (1 / 180)));
    const h = dt / sub;
    for (let i = 0; i < sub; i++) {
      const a = (-stiffness * (x - target) - damping * v) / mass;
      v += a * h;
      x += v * h;
    }
    if (Math.abs(x - target) < restDelta && Math.abs(v) < restSpeed) {
      finish();
      return;
    }
    emit();
    raf = requestAnimationFrame(tick);
  }

  function ensureRun() {
    if (destroyed) return;
    if (opt.immediate) {
      x = target;
      v = 0;
      emit();
      if (opt.onComplete) opt.onComplete();
      return;
    }
    if (running) return;
    last = performance.now();
    running = true;
    raf = requestAnimationFrame(tick);
  }

  function setTarget(next, options = {}) {
    target = next;
    if (options.velocity !== undefined) v = options.velocity;
    if (options.immediate) {
      if (raf) cancelAnimationFrame(raf);
      running = false;
      x = target;
      v = 0;
      emit();
      if (opt.onComplete) opt.onComplete();
      return;
    }
    ensureRun();
  }

  function stop() {
    if (raf) cancelAnimationFrame(raf);
    raf = 0;
    running = false;
  }

  if (opt.immediate) {
    x = target;
    v = 0;
    emit();
    if (opt.onComplete) queueMicrotask(opt.onComplete);
  } else if (opt.from !== undefined || opt.to !== undefined) {
    emit();
    if (opt.to !== undefined && opt.to !== opt.from) ensureRun();
  }

  return {
    setTarget,
    stop,
    get value() {
      return x;
    },
    get velocity() {
      return v;
    },
    get running() {
      return running;
    },
    destroy() {
      destroyed = true;
      stop();
    }
  };
}
