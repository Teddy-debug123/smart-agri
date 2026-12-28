import { reactive } from 'vue';
import { ping } from '../api/http';
import { SVC } from '../config';

// 6 个业务服务的健康检查（都经网关，路径与业务接口一致）
export const checks = [
  { name: 'agri-user', url: SVC.user + '/users/list' },
  { name: 'agri-farm', url: SVC.farm + '/farms' },
  { name: 'agri-device', url: SVC.device + '/devices' },
  { name: 'agri-data', url: SVC.data + '/data/latest?farmId=1' },
  { name: 'agri-alert', url: SVC.alert + '/alerts/rules' },
  { name: 'agri-market', url: SVC.market + '/products' }
];

export const health = reactive({
  checked: false,
  down: [],
  total: checks.length
});

export async function refreshHealth() {
  const results = await Promise.all(checks.map((c) => ping(c.url)));
  health.down = checks.filter((c, i) => !results[i]).map((c) => c.name);
  health.checked = true;
  return health;
}

let timer = null;
export function startHealthLoop(intervalMs = 30000) {
  refreshHealth();
  if (timer) clearInterval(timer);
  timer = setInterval(refreshHealth, intervalMs);
  return () => timer && clearInterval(timer);
}
