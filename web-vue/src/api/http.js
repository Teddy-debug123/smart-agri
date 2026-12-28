import { auth, setAuth, clearAuth } from '../store/auth';
import { API_BASE } from '../config';

let refreshing = null;

/** 访问令牌过期时用刷新令牌静默续期（单例，避免并发重复刷新） */
async function tryRefresh() {
  if (!auth.refreshToken) return false;
  if (!refreshing) {
    refreshing = (async () => {
      try {
        const res = await fetch(`${API_BASE}/users/refresh`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ refreshToken: auth.refreshToken })
        });
        const json = await res.json();
        if (json.code === 200 && json.data?.token) {
          setAuth(json.data.token, auth.user, json.data.refreshToken || auth.refreshToken);
          return true;
        }
      } catch (e) {
        /* 落到清理登录态 */
      }
      clearAuth();
      return false;
    })().finally(() => {
      setTimeout(() => {
        refreshing = null;
      }, 0);
    });
  }
  return refreshing;
}

/**
 * 统一请求封装：自动带 JWT、401 自动刷新重试、自动剥 R<T> 外壳、统一抛错
 * @param {string} path 形如 /users/login（网关前缀转发）
 * @param {{method?:string, body?:any, base?:string, headers?:object, _retried?:boolean}} opt
 */
export async function request(path, opt = {}) {
  const { method = 'GET', body, base, headers: extraHeaders } = opt;
  const headers = { 'Content-Type': 'application/json', ...(extraHeaders || {}) };
  if (auth.token) headers.Authorization = `Bearer ${auth.token}`;

  const res = await fetch((base || '') + path, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body)
  });

  if (res.status === 401 && auth.refreshToken && !opt._retried) {
    const ok = await tryRefresh();
    if (ok) return request(path, { ...opt, _retried: true });
  }

  let json;
  try {
    json = await res.json();
  } catch (e) {
    throw new Error(`响应不是 JSON（HTTP ${res.status}）`);
  }
  if (json.code !== 200) {
    const err = new Error(json.msg || '请求失败');
    err.status = res.status;
    err.code = json.code;
    throw err;
  }
  return json.data;
}

/** 健康探测：只看 HTTP 是否可达，不关心业务码；带 5 秒超时，避免端口被防火墙丢弃时一直挂起 */
export async function ping(url) {
  const ctrl = typeof AbortSignal !== 'undefined' && AbortSignal.timeout ? AbortSignal.timeout(5000) : undefined;
  try {
    const r = await fetch(url, { cache: 'no-store', signal: ctrl });
    return r.ok;
  } catch (e) {
    return false;
  }
}
