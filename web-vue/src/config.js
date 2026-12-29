// 后端地址配置：网关统一入口
// - 本地开发（npm run dev，5173）默认连本机网关 127.0.0.1:8080
// - 打包后静态部署时，自动用当前访问的主机名 + 8080
// - 想强制指定，就在 .env.local 里写 VITE_API_BASE=http://x.x.x.x:8080
const host = location.hostname || '127.0.0.1';
const isDevServer = location.port === '5173';

export const API_BASE =
  import.meta.env.VITE_API_BASE ||
  `http://${isDevServer ? '127.0.0.1' : host}:8080`;

// 各微服务（网关按前缀转发，路径不变，所以 base 都指向网关）
export const SVC = {
  user: API_BASE,
  farm: API_BASE,
  device: API_BASE,
  data: API_BASE,
  resource: API_BASE,
  suitability: API_BASE,
  alert: API_BASE,
  market: API_BASE,
  stress: API_BASE,
  forecast: API_BASE,
  meteo: API_BASE
};
