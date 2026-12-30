import { reactive } from 'vue';
import { ping } from '../api/http';
import { SVC } from '../config';

// 10 项能力探活（都经网关，路径与业务接口一致）：适宜性已并入 agri-resource、区域气象已并入 agri-env-forecast
export const checks = [
  { name: 'agri-user', label: '用户与权限', url: SVC.user + '/users/list' },
  { name: 'agri-farm', label: '农场与批次', url: SVC.farm + '/farms' },
  { name: 'agri-device', label: '设备与心跳', url: SVC.device + '/devices' },
  { name: 'agri-resource', label: '农业资源', url: SVC.resource + '/api/v1/parcels?page=1&size=1' },
  { name: 'agri-resource · 适宜性', label: '适宜性评估', url: SVC.suitability + '/api/v1/suitability/stats/overview' },
  { name: 'agri-stress', label: '胁迫诊断', url: SVC.stress + '/api/v1/stress/stats/overview' },
  { name: 'agri-env-forecast', label: '环境推演', url: SVC.forecast + '/api/v1/forecast/stats/overview' },
  { name: 'agri-env-forecast · 气象', label: '区域气象', url: SVC.meteo + '/api/v1/meteo/config' },
  { name: 'agri-alert', label: '阈值告警', url: SVC.alert + '/alerts/rules' },
  { name: 'agri-market', label: '农品商城', url: SVC.market + '/products' }
];

export const health = reactive({
  checked: false,
  down: [],
  total: checks.length,
  latency: {},
  services: checks.map((c) => ({ ...c, up: true, ms: 0 }))
});

export async function refreshHealth() {
  const started = performance.now();
  const results = await Promise.all(
    checks.map(async (c) => {
      const t0 = performance.now();
      const up = await ping(c.url);
      return { name: c.name, up, ms: Math.round(performance.now() - t0) };
    })
  );
  const list = results.map((r, i) => ({
    name: checks[i].name,
    label: checks[i].label,
    up: r.up,
    ms: r.ms
  }));
  health.services = list;
  health.down = list.filter((s) => !s.up).map((s) => s.name);
  health.latency = Object.fromEntries(list.map((s) => [s.name, s.ms]));
  health.checked = true;
  health.lastCheckedAt = Date.now();
  health.roundTripMs = Math.round(performance.now() - started);
  return health;
}

let timer = null;
export function startHealthLoop(intervalMs = 30000) {
  refreshHealth();
  if (timer) clearInterval(timer);
  timer = setInterval(refreshHealth, intervalMs);
  return () => timer && clearInterval(timer);
}
