<script setup>
/**
 * 封面页登录卡 · 奶油色实心卡（Oryzo 风格）
 * - 账号密码登录写入全局登录态后，由着陆页统一触发弹簧遮罩转场进入主控台
 * - QQ 跳转授权、微信扫码面板、注册链接跳转；扫码面板支持橡皮筋拖拽关闭
 * 本组件只负责表单与授权流程，视觉由 landing.css 的 .lg-* 决定
 */
import { computed, reactive, ref } from 'vue';
import Icon from '../Icon.vue';
import * as api from '../../api';
import { setAuth } from '../../store/auth';
import { openAuth, startOAuth } from '../../composables/useAuth';
import { useGestureDismiss } from '../../composables/useGestureDismiss';

const props = defineProps({
  /** 离开进度 0~1：登录成功后整卡向内收束，配合全屏遮罩转场 */
  exit: { type: Number, default: 0 }
});

const form = reactive({ username: 'farmer01', password: '123456' });
const busy = ref('');
const error = ref('');

const qrOpen = ref(false);
const qrUrl = ref('');
const qrConf = ref(null);
const qrBusy = ref(false);

const dismiss = useGestureDismiss(() => closeQr());

const qrStyle = computed(() => ({
  '--drag': `${dismiss.offset.value.toFixed(1)}px`,
  '--drag-p': dismiss.progress.value.toFixed(3)
}));

/** 演示二维码：确定性伪随机矩阵，与登录浮层口径一致 */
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

async function submit() {
  if (busy.value) return;
  error.value = '';
  busy.value = 'form';
  try {
    const res = await api.login(form.username.trim(), form.password);
    setAuth(res.token, res.user, res.refreshToken);
  } catch (e) {
    error.value = e.message || '登录失败，请检查账号密码';
  } finally {
    busy.value = '';
  }
}

async function oauthQq() {
  if (busy.value) return;
  error.value = '';
  busy.value = 'qq';
  try {
    await startOAuth('QQ', false);
  } catch (e) {
    error.value = e.message || 'QQ 授权暂不可用';
  } finally {
    busy.value = '';
  }
}

async function openWechat() {
  if (busy.value) return;
  error.value = '';
  busy.value = 'wechat';
  try {
    const conf = await api.oauthAuthorize('WECHAT', false);
    qrConf.value = conf;
    qrUrl.value = conf.simulated ? '' : conf.authorizeUrl;
    qrOpen.value = true;
  } catch (e) {
    error.value = e.message || '微信扫码暂不可用';
  } finally {
    busy.value = '';
  }
}

async function confirmWechat() {
  if (qrBusy.value || !qrConf.value) return;
  qrBusy.value = true;
  try {
    const res = await api.oauthCallback('WECHAT', { code: 'demo', state: qrConf.value.state });
    setAuth(res.token, res.user, res.refreshToken);
    qrOpen.value = false;
  } catch (e) {
    error.value = e.message || '微信授权失败';
  } finally {
    qrBusy.value = false;
  }
}

function closeQr() {
  qrOpen.value = false;
  qrUrl.value = '';
  qrConf.value = null;
  dismiss.reset();
}
</script>

<template>
  <form class="login-card" :style="{ '--exit': props.exit.toFixed(3) }" @submit.prevent="submit" novalidate>
    <header class="lg-head">
      <p class="lg-kicker">CONSOLE ACCESS</p>
      <h2 class="lg-title">进入控制台</h2>
    </header>

    <label class="lg-field">
      <span>账号 / 手机号</span>
      <input v-model="form.username" autocomplete="username" placeholder="farmer01" />
    </label>
    <label class="lg-field">
      <span>密码</span>
      <input v-model="form.password" type="password" autocomplete="current-password" placeholder="••••••" />
    </label>

    <p v-if="error" class="lg-error" role="alert">{{ error }}</p>

    <button type="submit" class="lg-submit" :disabled="!!busy">
      {{ busy === 'form' ? '验证中…' : '登录控制台' }}
      <Icon name="arrow-right" :size="15" hover />
    </button>

    <div class="lg-or"><span>OR</span></div>

    <div class="lg-oauth">
      <button type="button" class="lg-ghost" :disabled="!!busy" @click="oauthQq">
        <Icon name="at" :size="14" hover />QQ 授权
      </button>
      <button type="button" class="lg-ghost" :disabled="!!busy" @click="openWechat">
        <Icon name="qr" :size="14" hover />微信扫码
      </button>
    </div>

    <div class="lg-foot">
      <span>演示账号 farmer01 / 123456</span>
      <button type="button" class="lg-link" @click="openAuth('register')">注册账号</button>
    </div>
  </form>

  <!-- 微信扫码登录面板 · Rubber-band 拖拽关闭 -->
  <div v-if="qrOpen" class="qr-shell" :style="qrStyle">
    <div class="qr-scrim" @click="closeQr"></div>
    <div
      class="qr-panel"
      role="dialog"
      aria-label="微信扫码登录"
      @pointerdown="dismiss.onDown"
      @pointermove="dismiss.onMove"
      @pointerup="dismiss.onUp"
      @pointercancel="dismiss.onUp"
    >
      <div class="qr-grab" aria-hidden="true"><i></i></div>
      <div class="qr-head">
        <div>
          <p class="lg-kicker">WECHAT · SNSAPI_LOGIN</p>
          <b>微信扫码登录</b>
        </div>
        <button type="button" class="qr-close" aria-label="关闭扫码面板" @click="closeQr">
          <Icon name="close" :size="14" />
        </button>
      </div>

      <div class="qr-body">
        <iframe v-if="qrUrl" :src="qrUrl" title="微信扫码授权" frameborder="0"></iframe>
        <svg v-else viewBox="0 0 21 21" class="qr-svg" aria-label="演示二维码">
          <rect x="0" y="0" width="21" height="21" fill="#f6edda" />
          <rect
            v-for="(c, i) in qrCells"
            v-show="c"
            :key="i"
            :x="i % 21"
            :y="Math.floor(i / 21)"
            width="1"
            height="1"
            fill="#141210"
          />
          <path d="M1 1h5v5H1zM15 1h5v5h-5zM1 15h5v5H1z" fill="none" stroke="#141210" stroke-width="1.4" />
        </svg>
      </div>

      <p class="qr-note">
        {{ qrUrl ? '扫码成功后自动登录，本面板将自动关闭' : '未配置微信开放平台 appId，当前为演示授权，流程与正式一致' }}
      </p>
      <button v-if="!qrUrl" type="button" class="qr-confirm" :disabled="qrBusy" @click="confirmWechat">
        {{ qrBusy ? '授权中…' : '模拟扫码授权' }}
      </button>
      <span class="qr-tip">向下拖拽可关闭</span>
    </div>
  </div>
</template>