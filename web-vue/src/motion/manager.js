/**
 * 全局动效调度中心
 * - 统一管理：动效总开关、降低动效强度（无障碍）、弹簧物理预设与自定义参数、深浅主题、视差开关
 * - 统一积分：所有微服务页面复用同一套弹簧参数与全局指针 / 滚动能量
 * - 自动降级：系统 prefers-reduced-motion 或用户关闭动效后，交互直接落位、不产生位移与粒子
 */
import { reactive, watch } from 'vue';
import { SPRING_PRESETS, createSpring, springEasing, clamp } from './spring';

const STORAGE_KEY = 'smart-agri-motion-v1';

const prefersReduced =
  typeof window !== 'undefined' &&
  window.matchMedia &&
  window.matchMedia('(prefers-reduced-motion: reduce)').matches;

const prefersDark =
  typeof window !== 'undefined' &&
  window.matchMedia &&
  window.matchMedia('(prefers-color-scheme: dark)').matches;

function cloneParams() {
  const out = {};
  Object.keys(SPRING_PRESETS).forEach((key) => {
    const p = SPRING_PRESETS[key];
    out[key] = { stiffness: p.stiffness, damping: p.damping, mass: p.mass };
  });
  return out;
}

function loadSaved() {
  try {
    return JSON.parse(localStorage.getItem(STORAGE_KEY) || 'null');
  } catch (e) {
    return null;
  }
}

const saved = loadSaved();
const baseParams = cloneParams();

/** 全局响应式动效设置 */
export const motion = reactive({
  enabled: saved?.enabled ?? true,
  // 0.2 ~ 1；越低越克制，0.6 以下视为“降低动效强度”
  intensity: typeof saved?.intensity === 'number' ? clamp(saved.intensity, 0.2, 1) : prefersReduced ? 0.4 : 1,
  preset: saved?.preset && SPRING_PRESETS[saved.preset] ? saved.preset : 'smooth',
  theme: saved?.theme === 'dark' || saved?.theme === 'light' ? saved.theme : prefersDark ? 'dark' : 'light',
  parallax: saved?.parallax ?? true,
  params: saved?.params
    ? Object.fromEntries(
        Object.keys(baseParams).map((k) => [
          k,
          {
            stiffness: saved.params[k]?.stiffness ?? baseParams[k].stiffness,
            damping: saved.params[k]?.damping ?? baseParams[k].damping,
            mass: saved.params[k]?.mass ?? baseParams[k].mass
          }
        ])
      )
    : baseParams
});

/** 全局指针与滚动能量（视差、液态玻璃共用） */
export const pointer = reactive({
  x: 0,
  y: 0,
  nx: 0,
  ny: 0,
  energy: 0,
  active: false
});

export const scrollInfo = reactive({
  y: 0,
  progress: 0,
  energy: 0,
  direction: 1
});

export const isReduced = () => !motion.enabled || motion.intensity < 0.6 || prefersReduced;
export const intensityScale = () => (motion.enabled ? (prefersReduced ? Math.min(motion.intensity, 0.45) : motion.intensity) : 0);

/**
 * 解析某个预设经过“无障碍 / 降强度”修正后的物理参数
 * 降低强度时会抬高阻尼比，使过冲趋近于 0，同时不改变最终落点。
 */
export function resolveParams(preset = motion.preset, overrides = {}) {
  const base = motion.params[preset] || baseParams[preset] || baseParams.smooth;
  const stiffness = Math.max(20, overrides.stiffness ?? base.stiffness);
  const mass = Math.max(0.1, overrides.mass ?? base.mass);
  const rawDamping = overrides.damping ?? base.damping;
  const critical = 2 * Math.sqrt(stiffness * mass);
  const zeta = rawDamping / critical;
  let damping = rawDamping;
  if (motion.intensity < 1) {
    const targetZeta = Math.min(1.08, zeta + (1 - zeta) * (1 - motion.intensity) * 0.95);
    damping = targetZeta * critical;
  }
  return {
    stiffness,
    damping,
    mass,
    critical,
    zeta: damping / critical,
    durationHint: Math.round((Math.PI * 2 * mass * 1000) / Math.sqrt(stiffness * mass)),
    immediate: !motion.enabled || motion.intensity <= 0.08
  };
}

/** 创建受全局动效设置约束的弹簧控制器 */
export function createManagedSpring(opt = {}) {
  const resolved = resolveParams(opt.preset || motion.preset, {
    stiffness: opt.stiffness,
    damping: opt.damping,
    mass: opt.mass
  });
  return createSpring({
    ...opt,
    stiffness: resolved.stiffness,
    damping: resolved.damping,
    mass: resolved.mass,
    immediate: opt.immediate ?? resolved.immediate
  });
}

/** 简写：0 → 1 的进度弹簧，用于入场、展开、拖拽回弹等 */
export function runSpring(opt = {}) {
  const from = opt.from ?? 0;
  const to = opt.to ?? 1;
  return createManagedSpring({
    ...opt,
    from,
    to,
    onUpdate: opt.onUpdate
  });
}

/** 把主题 / 动效状态写到 <html>，同时刷新 CSS 弹簧变量 */
export function applyMotionSettings() {
  if (typeof document === 'undefined') return;
  const root = document.documentElement;
  root.dataset.theme = motion.theme;
  root.dataset.motion = !motion.enabled ? 'off' : motion.intensity < 0.6 || prefersReduced ? 'reduced' : 'full';
  root.style.colorScheme = motion.theme;
  root.style.setProperty('--motion-scale', String(intensityScale()));
  root.style.setProperty('--motion-intensity', String(motion.intensity));
  root.style.setProperty('--parallax-scale', motion.enabled && motion.parallax ? String(motion.intensity) : '0');

  // 为 border-radius / max-height 等不便逐帧驱动的属性生成物理曲线
  const eases = {};
  Object.keys(SPRING_PRESETS).forEach((key) => {
    const p = motion.params[key] || baseParams[key];
    const zeta = p.damping / (2 * Math.sqrt(p.stiffness * Math.max(0.1, p.mass)));
    // 降强度时压低 CSS 曲线过冲
    const damp = motion.intensity < 0.6 ? Math.max(p.damping, 2 * Math.sqrt(p.stiffness * Math.max(0.1, p.mass)) * 1.02) : p.damping;
    eases[key] = springEasing(key, { ...p, damping: damp, zeta });
  });
  root.style.setProperty('--spring-ease-snappy', eases.snappy);
  root.style.setProperty('--spring-ease-smooth', eases.smooth);
  root.style.setProperty('--spring-ease-bouncy', eases.bouncy);
  root.style.setProperty('--spring-ease', motion.intensity < 0.6 ? `linear(${Array.from({ length: 24 }, (_, i) => (i / 23).toFixed(3)).join(', ')})` : eases[motion.preset]);
}

export function setPreset(name) {
  if (SPRING_PRESETS[name]) motion.preset = name;
}

export function updatePresetParams(name, patch) {
  if (!motion.params[name]) return;
  const p = motion.params[name];
  if (patch.stiffness !== undefined) p.stiffness = clamp(Number(patch.stiffness), 60, 760);
  if (patch.damping !== undefined) p.damping = clamp(Number(patch.damping), 6, 80);
  if (patch.mass !== undefined) p.mass = clamp(Number(patch.mass), 0.3, 2.6);
  applyMotionSettings();
}

export function resetPresetParams(name = motion.preset) {
  const origin = SPRING_PRESETS[name];
  if (!origin) return;
  motion.params[name] = { stiffness: origin.stiffness, damping: origin.damping, mass: origin.mass };
  applyMotionSettings();
}

export function setMotionEnabled(v) {
  motion.enabled = !!v;
}

export function setIntensity(v) {
  motion.intensity = clamp(Number(v), 0.2, 1);
}

export function setTheme(theme) {
  motion.theme = theme === 'dark' ? 'dark' : 'light';
}

export function toggleTheme() {
  setTheme(motion.theme === 'dark' ? 'light' : 'dark');
}

export function resetMotionSettings() {
  motion.enabled = true;
  motion.intensity = prefersReduced ? 0.4 : 1;
  motion.preset = 'smooth';
  motion.theme = prefersDark ? 'dark' : 'light';
  motion.parallax = true;
  motion.params = cloneParams();
  applyMotionSettings();
}

let persistTimer = 0;
watch(
  motion,
  () => {
    clearTimeout(persistTimer);
    persistTimer = setTimeout(() => {
      try {
        localStorage.setItem(STORAGE_KEY, JSON.stringify(motion));
      } catch (e) {
        /* 隐私模式下忽略持久化 */
      }
    }, 120);
    applyMotionSettings();
  },
  { deep: true }
);

watch(
  () => [motion.theme, motion.enabled, motion.intensity, motion.preset, motion.params],
  applyMotionSettings,
  { deep: true }
);

/* ---------- 全局指针 / 滚动监听 ---------- */
let bound = false;
let lastPointer = { x: 0, y: 0, t: 0 };
let pointerDecay = 0;
let lastScrollY = 0;
let lastScrollT = 0;
let scrollDecay = 0;

function onPointerMove(e) {
  const w = window.innerWidth || 1;
  const h = window.innerHeight || 1;
  const now = performance.now();
  const dt = Math.max(8, now - lastPointer.t);
  const dx = e.clientX - lastPointer.x;
  const dy = e.clientY - lastPointer.y;
  const speed = lastPointer.t ? Math.hypot(dx, dy) / dt : 0;
  pointer.x = e.clientX;
  pointer.y = e.clientY;
  pointer.nx = clamp((e.clientX / w) * 2 - 1, -1, 1);
  pointer.ny = clamp((e.clientY / h) * 2 - 1, -1, 1);
  pointer.active = true;
  pointer.energy = Math.max(pointer.energy, clamp(speed / 2.4, 0, 1));
  lastPointer = { x: e.clientX, y: e.clientY, t: now };

  const root = document.documentElement;
  root.style.setProperty('--mx', `${e.clientX}px`);
  root.style.setProperty('--my', `${e.clientY}px`);
  root.style.setProperty('--pnx', pointer.nx.toFixed(4));
  root.style.setProperty('--pny', pointer.ny.toFixed(4));
  root.style.setProperty('--pointer-energy', pointer.energy.toFixed(3));

  clearTimeout(pointerDecay);
  pointerDecay = setTimeout(() => {
    pointer.energy = 0;
    pointer.active = false;
    root.style.setProperty('--pointer-energy', '0');
  }, 140);
}

function onScroll() {
  const y = window.scrollY || document.documentElement.scrollTop || 0;
  const now = performance.now();
  const dt = Math.max(8, now - lastScrollT);
  const dy = y - lastScrollY;
  const progress = clamp(y / 180, 0, 1);
  scrollInfo.y = y;
  scrollInfo.progress = progress;
  scrollInfo.direction = dy >= 0 ? 1 : -1;
  scrollInfo.energy = Math.max(scrollInfo.energy * 0.4, clamp(Math.abs(dy) / dt / 1.8, 0, 1));
  lastScrollY = y;
  lastScrollT = now;
  const root = document.documentElement;
  root.style.setProperty('--scroll-progress', progress.toFixed(4));
  root.style.setProperty('--scroll-y', `${y}px`);
  root.style.setProperty('--scroll-energy', scrollInfo.energy.toFixed(3));

  clearTimeout(scrollDecay);
  scrollDecay = setTimeout(() => {
    scrollInfo.energy = 0;
    root.style.setProperty('--scroll-energy', '0');
  }, 140);
}

let initialized = false;

/** 在应用 mount 之前调用一次 */
export function initMotion() {
  applyMotionSettings();
  if (initialized || typeof window === 'undefined') return;
  initialized = true;
  if (prefersReduced) {
    // 首次进入如果系统要求减少动效，则强制柔和档
    if (!saved) motion.intensity = 0.4;
    document.documentElement.dataset.motion = 'reduced';
  }
  window.addEventListener('pointermove', onPointerMove, { passive: true });
  window.addEventListener('scroll', onScroll, { passive: true });
  onScroll();
  if (!bound) bound = true;
}
