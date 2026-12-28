/**
 * 粒子式状态弥散反馈
 * 仅作为操作完成的瞬时反馈：成功为柔和绿粒子，告警 / 失败为橙红粒子。
 * 不承载文字与业务数据，默认约 0.9s 内消散，不遮挡信息。
 */
import { reactive } from 'vue';
import { motion, intensityScale } from './manager';

export const particles = reactive({ list: [] });

const PALETTES = {
  success: ['#6fbf93', '#9dd8b7', '#4c9c76', '#c5e7d2'],
  warn: ['#dd955c', '#e57d63', '#ecb489', '#d97f52'],
  error: ['#df7867', '#e59a72', '#d96a5c', '#efb6a7'],
  info: ['#8fb4a0', '#c4d8cb', '#6f9282', '#dce8df']
};

let seq = 0;
const timers = new Set();

function prefersReduced() {
  return typeof window !== 'undefined' && window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
}

function spawn(x, y, kind = 'success', spread = 1) {
  if (!motion.enabled || prefersReduced()) return;
  const intensity = intensityScale();
  if (intensity <= 0.08) return;
  const palette = PALETTES[kind] || PALETTES.success;
  const count = Math.round((kind === 'warn' || kind === 'error' ? 14 : 18) * Math.max(0.35, intensity));
  const batch = [];
  for (let i = 0; i < count; i++) {
    const id = ++seq;
    const angle = (Math.PI * 2 * i) / count + (Math.random() - 0.5) * 0.55;
    const radius = (26 + Math.random() * 46) * spread * (0.55 + intensity * 0.45);
    batch.push({
      id,
      x: x + (Math.random() - 0.5) * 10,
      y: y + (Math.random() - 0.5) * 10,
      dx: Math.cos(angle) * radius,
      dy: Math.sin(angle) * radius - 10,
      size: 2.4 + Math.random() * 3.6,
      delay: Math.random() * 70,
      duration: 560 + Math.random() * 340,
      color: palette[i % palette.length],
      kind
    });
  }
  particles.list.push(...batch);
  const end = setTimeout(() => {
    const ids = new Set(batch.map((p) => p.id));
    particles.list = particles.list.filter((p) => !ids.has(p.id));
    timers.delete(end);
  }, 1250);
  timers.add(end);
}

/** 以某个 DOM 元素中心为原点触发弥散 */
export function burstFrom(el, kind = 'success', spread = 1) {
  let x = (window.innerWidth || 1200) - 150;
  let y = 70;
  if (el && el.getBoundingClientRect) {
    const r = el.getBoundingClientRect();
    if (r.width || r.height) {
      x = r.left + r.width / 2;
      y = r.top + r.height / 2;
    }
  }
  spawn(x, y, kind, spread);
}

/** 以视口坐标触发 */
export function burstAt(x, y, kind = 'success', spread = 1) {
  spawn(x, y, kind, spread);
}

/** 兼容：从事件对象 / 元素触发 */
export function burstToEvent(e, kind = 'success') {
  if (e?.currentTarget) burstFrom(e.currentTarget, kind);
}
