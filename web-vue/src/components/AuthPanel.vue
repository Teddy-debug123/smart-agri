<script setup>
/**
 * 液态玻璃登录 / 注册 / 找回密码浮面板 + QQ·微信 OAuth 入口 + 微信扫码弹窗
 * Interactive Dismiss 手势关闭由 DismissPanel 提供；QQ 跳转授权、微信 iframe 扫码
 */
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue';
import DismissPanel from './DismissPanel.vue';
import Icon from './Icon.vue';
import * as api from '../api';
import { setAuth } from '../store/auth';
import {
  authUI,
  closeAuth,
  closeQr,
  handleOAuthMessage,
  openWechatQr,
  simulateWechatScan,
  startOAuth
} from '../composables/useAuth';
import { toast } from '../composables/useToast';

const loading = ref(false);
const error = ref('');
const providers = ref(null);
const oauthBusy = ref('');

const loginForm = reactive({ username: 'farmer01', password: '123456' });
const registerForm = reactive({ username: '', password: '', nickname: '', farmName: '' });
const resetForm = reactive({ username: '', code: '', newPassword: '' });
const resetSent = ref(false);
const demoCode = ref('');

const mode = computed(() => authUI.mode);
const title = computed(() => (mode.value === 'register' ? '创建账号' : mode.value === 'reset' ? '找回密码' : '登录控制台'));

function switchMode(m) {
  error.value = '';
  authUI.mode = m;
}

async function submitLogin() {
  if (loading.value) return;
  error.value = '';
  loading.value = true;
  try {
    const res = await api.login(loginForm.username.trim(), loginForm.password);
    setAuth(res.token, res.user, res.refreshToken);
    closeAuth();
    toast(`欢迎回来，${res.user?.displayName || res.user?.username}`, 'success');
  } catch (e) {
    error.value = e.message || '登录失败';
  } finally {
    loading.value = false;
  }
}

async function submitRegister() {
  if (loading.value) return;
  error.value = '';
  loading.value = true;
  try {
    const res = await api.register({
      username: registerForm.username.trim(),
      password: registerForm.password,
      nickname: registerForm.nickname.trim(),
      farmName: registerForm.farmName.trim()
    });
    setAuth(res.token, res.user, res.refreshToken);
    closeAuth();
    toast('注册成功，已自动登录', 'success');
  } catch (e) {
    error.value = e.message || '注册失败';
  } finally {
    loading.value = false;
  }
}

async function sendResetCode() {
  if (!resetForm.username.trim()) {
    error.value = '请先输入账号';
    return;
  }
  error.value = '';
  try {
    const res = await api.requestResetCode(resetForm.username.trim());
    resetSent.value = true;
    demoCode.value = res?.demoCode || '';
    if (demoCode.value) resetForm.code = demoCode.value;
    toast(res?.message || '验证码已发送', 'info');
  } catch (e) {
    error.value = e.message;
  }
}

async function submitReset() {
  if (loading.value) return;
  error.value = '';
  loading.value = true;
  try {
    await api.resetPassword({
      username: resetForm.username.trim(),
      code: resetForm.code.trim(),
      newPassword: resetForm.newPassword
    });
    toast('密码已重置，请使用新密码登录', 'success');
    loginForm.username = resetForm.username.trim();
    switchMode('login');
  } catch (e) {
    error.value = e.message || '重置失败';
  } finally {
    loading.value = false;
  }
}

async function oauth(provider) {
  if (oauthBusy.value) return;
  error.value = '';
  oauthBusy.value = provider;
  try {
    if (provider === 'WECHAT' && providers.value?.WECHAT?.simulated) {
      openWechatQr(false);
      return;
    }
    const r = await startOAuth(provider, false);
    if (r.done) {
      closeAuth();
      const u = r.result?.user;
      toast(`${r.result?.created ? '已自动注册并登录' : '授权登录成功'}：${u?.displayName || u?.username || ''}`, 'success');
    }
  } catch (e) {
    error.value = e.message || '第三方授权失败';
  } finally {
    oauthBusy.value = '';
  }
}

/* 演示二维码：确定性伪随机矩阵，仅用于未配置 appId 的本地演示 */
const qrCells = computed(() => {
  const cells = [];
  let seed = 20261228;
  const rand = () => {
    seed = (seed * 1103515245 + 12345) % 2147483648;
    return seed / 2147483648;
  };
  for (let y = 0; y < 21; y++) {
    for (let x = 0; x < 21; x++) {
      const corner = (x < 7 && y < 7) || (x > 13 && y < 7) || (x < 7 && y > 13);
      cells.push(corner ? false : rand() > 0.52);
    }
  }
  return cells;
});

function onMessage(e) {
  handleOAuthMessage(e.data);
}

onMounted(async () => {
  window.addEventListener('message', onMessage);
  try {
    providers.value = await api.oauthProviders();
  } catch (e) {
    providers.value = null;
  }
});
onBeforeUnmount(() => window.removeEventListener('message', onMessage));
</script>

<template>
  <!-- 登录 / 注册 / 找回密码 -->
  <DismissPanel
    :open="authUI.open"
    side="center"
    :title="title"
    eyebrow="AGRI-USER · OAUTH 2.0"
    :subtitle="authUI.reason || '账号密码、QQ、微信三种方式进入智慧农业控制台'"
    width="420px"
    @update:open="(v) => { if (!v) closeAuth(); }"
  >
    <div class="auth-panel">
      <div v-if="mode !== 'reset'" class="auth-tabs">
        <button type="button" :class="{ on: mode === 'login' }" @click="switchMode('login')">登录</button>
        <button type="button" :class="{ on: mode === 'register' }" @click="switchMode('register')">注册</button>
      </div>

      <form v-if="mode === 'login'" class="auth-form" @submit.prevent="submitLogin">
        <label class="field">
          <span>账号 / 手机号</span>
          <div class="input-wrap"><Icon name="user" :size="15" /><input v-model="loginForm.username" autocomplete="username" placeholder="请输入账号" /></div>
        </label>
        <label class="field">
          <span>密码</span>
          <div class="input-wrap"><Icon name="key" :size="15" /><input v-model="loginForm.password" type="password" autocomplete="current-password" placeholder="请输入密码" /></div>
        </label>
        <button type="submit" class="btn primary lg auth-submit" :disabled="loading">{{ loading ? '验证中…' : '登录' }}</button>
        <div class="auth-links">
          <button type="button" class="link-btn" @click="switchMode('reset')">忘记密码？</button>
          <span class="auth-demo">演示账号 farmer01 / 123456</span>
        </div>
      </form>

      <form v-else-if="mode === 'register'" class="auth-form" @submit.prevent="submitRegister">
        <label class="field">
          <span>账号</span>
          <div class="input-wrap"><Icon name="user" :size="15" /><input v-model="registerForm.username" placeholder="4-32 位字母或数字" /></div>
        </label>
        <label class="field">
          <span>密码</span>
          <div class="input-wrap"><Icon name="key" :size="15" /><input v-model="registerForm.password" type="password" autocomplete="new-password" placeholder="至少 6 位" /></div>
        </label>
        <label class="field">
          <span>昵称（选填）</span>
          <div class="input-wrap"><Icon name="leaf" :size="15" /><input v-model="registerForm.nickname" placeholder="例如：张建国" /></div>
        </label>
        <label class="field">
          <span>农场名称（选填）</span>
          <div class="input-wrap"><Icon name="farm" :size="15" /><input v-model="registerForm.farmName" placeholder="例如：青岛绿野家庭农场" /></div>
        </label>
        <button type="submit" class="btn primary lg auth-submit" :disabled="loading">{{ loading ? '创建中…' : '注册并登录' }}</button>
      </form>

      <form v-else class="auth-form" @submit.prevent="submitReset">
        <label class="field">
          <span>账号</span>
          <div class="input-wrap"><Icon name="user" :size="15" /><input v-model="resetForm.username" placeholder="需要找回的账号" /></div>
        </label>
        <div class="reset-row">
          <label class="field">
            <span>验证码</span>
            <div class="input-wrap"><Icon name="shield" :size="15" /><input v-model="resetForm.code" placeholder="6 位验证码" /></div>
          </label>
          <button type="button" class="btn ghost sm reset-send" @click="sendResetCode">{{ resetSent ? '重新发送' : '发送验证码' }}</button>
        </div>
        <p v-if="demoCode" class="auth-demo-code">演示验证码：<b>{{ demoCode }}</b>（生产环境走短信通道）</p>
        <label class="field">
          <span>新密码</span>
          <div class="input-wrap"><Icon name="key" :size="15" /><input v-model="resetForm.newPassword" type="password" autocomplete="new-password" placeholder="至少 6 位" /></div>
        </label>
        <button type="submit" class="btn primary lg auth-submit" :disabled="loading">{{ loading ? '提交中…' : '重置密码' }}</button>
        <div class="auth-links"><button type="button" class="link-btn" @click="switchMode('login')">返回登录</button></div>
      </form>

      <p v-if="error" class="auth-error"><Icon name="warning" :size="13" />{{ error }}</p>

      <template v-if="mode !== 'reset'">
        <div class="auth-divider"><span>或使用第三方账号</span></div>
        <div class="oauth-row">
          <button type="button" class="oauth-btn qq" :disabled="!!oauthBusy" @click="oauth('QQ')">
            <Icon name="at" :size="17" anim="pulse" hover />QQ 登录
          </button>
          <button type="button" class="oauth-btn wechat" :disabled="!!oauthBusy" @click="oauth('WECHAT')">
            <Icon name="message" :size="17" anim="pulse" hover />微信登录
          </button>
        </div>
        <p class="oauth-note">
          <Icon name="info" :size="12" />
          {{ providers?.mode === 'LIVE' ? '已接入 QQ / 微信开放平台 OAuth2.0' : '未配置开放平台 appId，当前为演示授权模式，流程与正式一致' }}
        </p>
      </template>
    </div>
  </DismissPanel>

  <!-- 微信扫码弹窗 -->
  <DismissPanel
    :open="!!authUI.qr"
    side="center"
    title="微信扫码登录"
    eyebrow="WECHAT · SNSAPI_LOGIN"
    subtitle="使用微信扫描二维码完成授权，未绑定账号将自动注册"
    width="360px"
    @update:open="(v) => { if (!v) closeQr(); }"
  >
    <div class="qr-panel">
      <div v-if="authUI.qr?.simulated" class="qr-demo">
        <svg viewBox="0 0 21 21" class="qr-svg" aria-label="演示二维码">
          <rect x="0" y="0" width="21" height="21" fill="#ffedd7" />
          <rect v-for="(c, i) in qrCells" v-show="c" :key="i" :x="i % 21" :y="Math.floor(i / 21)" width="1" height="1" fill="#100904" />
          <path d="M1 1h5v5H1zM15 1h5v5h-5zM1 15h5v5H1z" fill="none" stroke="#100904" stroke-width="1.4" />
        </svg>
        <p>演示环境二维码 · 未配置微信开放平台 appId</p>
        <button type="button" class="btn primary" @click="simulateWechatScan">
          <Icon name="scan" :size="15" />模拟扫码授权
        </button>
      </div>
      <div v-else class="qr-live">
        <iframe v-if="authUI.qr?.url" :src="authUI.qr.url" title="微信扫码授权" frameborder="0"></iframe>
        <p>扫码成功后此窗口将自动关闭</p>
      </div>
    </div>
  </DismissPanel>
</template>
