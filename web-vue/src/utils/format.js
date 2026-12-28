/** 展示格式化与本地导出工具 */

export const farmTypeText = { 1: '大田', 2: '大棚', 3: '果园' };
export const gradeText = { EXCELLENT: '优秀', GOOD: '良好', FAIR: '一般', POOR: '较差' };
export const riskText = { LOW: '低风险', MEDIUM: '中风险', HIGH: '高风险', CRITICAL: '严重风险' };
export const zoneText = { OPTIMAL: '最适区', SUITABLE: '适宜区', MARGINAL: '边缘区', UNSUITABLE: '不适宜区' };
export const levelText = { 1: '提示', 2: '警告', 3: '严重' };
export const triggerText = { MANUAL: '人工触发', BATCH: '批量评估', EVENT: '事件驱动', AUTO: '自动重算' };
export const statusGradeTone = (grade) => {
  if (grade === 'EXCELLENT') return 'complete';
  if (grade === 'GOOD') return 'running';
  if (grade === 'FAIR') return 'warn';
  return 'error';
};
export const riskStage = (risk) => {
  if (risk === 'HIGH' || risk === 'CRITICAL') return 'error';
  if (risk === 'MEDIUM') return 'warn';
  return 'complete';
};

export function fmtNum(v, digits = 1) {
  const n = Number(v);
  if (!Number.isFinite(n)) return '-';
  return n.toFixed(digits);
}

export function fmtDate(v, mode = 'minute') {
  if (!v) return '-';
  const s = String(v).replace('T', ' ');
  if (mode === 'date') return s.slice(0, 10);
  if (mode === 'time') return s.slice(11, 16);
  return s.slice(0, 16);
}

export function shortHash(v, len = 8) {
  if (!v) return '—';
  const s = String(v);
  return s.length > len ? `${s.slice(0, len)}…` : s;
}

export function downloadText(filename, content, mime = 'text/csv;charset=utf-8') {
  const blob = new Blob(['\ufeff' + content], { type: mime });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1200);
}

export function toCsv(rows) {
  return rows
    .map((row) =>
      row
        .map((cell) => {
          const s = cell === null || cell === undefined ? '' : String(cell);
          return /[",\n]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s;
        })
        .join(',')
    )
    .join('\n');
}

/** 计算指标在阈值区间中的位置（0~100），用于分段进度展示 */
export function ratioInRange(value, min, max) {
  const v = Number(value);
  const lo = Number(min);
  const hi = Number(max);
  if (!Number.isFinite(v) || !Number.isFinite(lo) || !Number.isFinite(hi) || hi <= lo) return 0;
  return Math.min(100, Math.max(0, ((v - lo) / (hi - lo)) * 100));
}
