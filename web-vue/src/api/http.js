import { auth } from '../store/auth';

/**
 * 统一请求封装：自动带 JWT、自动剥 R<T> 外壳、统一抛错
 * @param {string} path 形如 /users/login（网关前缀转发）
 * @param {{method?:string, body?:any, base?:string, raw?:boolean}} opt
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

  let json;
  try {
    json = await res.json();
  } catch (e) {
    throw new Error(`响应不是 JSON（HTTP ${res.status}）`);
  }
  if (json.code !== 200) throw new Error(json.msg || '请求失败');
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
