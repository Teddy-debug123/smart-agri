/**
 * 全局登录态与 OAuth 流程中枢
 * - authUI 驱动导航右上角：登录/注册浮面板、微信扫码弹窗、权限拦截引导
 * - startOAuth 统一处理 QQ 跳转授权 / 微信扫码 / 演示授权三种模式
 * - 所有写操作通过 ensureAuth 做游客拦截
 */
import { computed, reactive } from 'vue';
import { auth, setAuth, clearAuth } from '../store/auth';
import * as api from '../api';
import { toast } from './useToast';

export const authUI = reactive({
  open: false,
  mode: 'login', // login | register | reset
  reason: '',
  qr: null // { provider, url, simulated, bind }
});

export const isLoggedIn = computed(() => !!(auth.token && auth.user));
export const isGuest = computed(() => !isLoggedIn.value);
export const currentUser = computed(() => auth.user);
export const roleLabel = computed(() => {
  if (!isLoggedIn.value) return '游客';
  return auth.user?.role === 2 ? '管理员' : '农户';
});
export const boundState = computed(() => auth.user?.bound || { QQ: false, WECHAT: false });

export function openAuth(mode = 'login', reason = '') {
  authUI.mode = mode;
  authUI.reason = reason;
  authUI.open = true;
}

export function closeAuth() {
  authUI.open = false;
  authUI.reason = '';
}

/** 写操作统一入口：游客弹出登录引导并返回 false */
export function ensureAuth(action = '该操作') {
  if (isLoggedIn.value) return true;
  openAuth('login', `${action}需要登录账号，游客仅可查看实况与时序数据`);
  toast(`游客模式：${action}请先登录`, 'warn');
  return false;
}

export async function refreshProfile() {
  if (!auth.token) return null;
  const me = await api.getMe();
  auth.user = me;
  return me;
}

export async function logout() {
  try {
    await api.logout();
  } catch (e) {
    /* 本地登录态无论如何都要清理 */
  }
  clearAuth();
  toast('已安全退出登录', 'info');
}

function applyOAuthResult(result) {
  if (result?.token) {
    setAuth(result.token, result.user, result.refreshToken || null);
  }
  return result;
}

/**
 * 发起 OAuth 授权
 * @returns {Promise<{done:boolean, mode?:string, result?:object}>}
 *  done=true 表示演示模式已直接完成；mode='popup' 等待 QQ 授权页回跳；mode='qr' 等待扫码回调
 */
export async function startOAuth(provider, bind = false) {
  const conf = await api.oauthAuthorize(provider, bind);
  if (conf.simulated) {
    const result = applyOAuthResult(await api.oauthCallback(provider, { code: 'demo', state: conf.state }));
    if (bind && !result?.token) await refreshProfile();
    return { done: true, result };
  }
  if (provider === 'QQ') {
    window.open(conf.authorizeUrl, 'agri-qq-oauth', 'width=620,height=720,menubar=no,toolbar=no');
    return { done: false, mode: 'popup' };
  }
  authUI.qr = { provider, url: conf.authorizeUrl, simulated: false, bind };
  return { done: false, mode: 'qr' };
}

/** 授权回调（QQ postMessage / 微信 iframe 重定向）统一处理 */
export async function handleOAuthMessage(payload) {
  if (!payload || payload.type !== 'agri-oauth') return;
  authUI.qr = null;
  if (!payload.ok) {
    toast(payload.message || '第三方授权失败', 'error');
    return;
  }
  const result = applyOAuthResult(payload.result);
  if (result?.token) {
    closeAuth();
    toast(`${result.created ? '已自动注册并登录' : '登录成功'}：${result.user?.displayName || result.user?.username}`, 'success');
  } else {
    await refreshProfile();
    toast(`${payload.provider === 'QQ' ? 'QQ' : '微信'}绑定成功`, 'success');
  }
}

/** 演示微信扫码：直接走模拟授权回调 */
export async function simulateWechatScan() {
  const qr = authUI.qr;
  if (!qr) return;
  const conf = await api.oauthAuthorize('WECHAT', qr.bind);
  const result = applyOAuthResult(await api.oauthCallback('WECHAT', { code: 'demo', state: conf.state }));
  authUI.qr = null;
  if (result?.token) {
    closeAuth();
    toast(`微信授权登录成功：${result.user?.displayName || result.user?.username}`, 'success');
  } else {
    await refreshProfile();
    toast('微信绑定成功', 'success');
  }
  return result;
}

export function openWechatQr(bind = false) {
  authUI.qr = { provider: 'WECHAT', url: '', simulated: true, bind };
}

export function closeQr() {
  authUI.qr = null;
}
