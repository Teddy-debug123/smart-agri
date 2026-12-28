<script setup>
/**
 * 已登录用户胶囊 + Elastic 弹簧下拉菜单
 * 个人中心 / 修改密码 / 绑定·解绑 QQ 与微信（对勾状态）/ 退出登录
 */
import { computed, onBeforeUnmount, ref } from 'vue';
import { useRouter } from 'vue-router';
import Icon from './Icon.vue';
import * as api from '../api';
import { auth } from '../store/auth';
import { boundState, logout, refreshProfile, startOAuth } from '../composables/useAuth';
import { toast } from '../composables/useToast';

const router = useRouter();
const open = ref(false);
const busy = ref(false);

const user = computed(() => auth.user || {});
const initial = computed(() => (user.value.displayName || user.value.nickname || user.value.username || '农').slice(0, 1));

function go(path) {
  open.value = false;
  router.push(path).catch(() => {});
}

async function toggleBind(provider) {
  if (busy.value) return;
  busy.value = true;
  const label = provider === 'QQ' ? 'QQ' : '微信';
  try {
    if (boundState.value[provider]) {
      await api.oauthUnbind(provider);
      await refreshProfile();
      toast(`已解绑${label}`, 'info');
    } else {
      open.value = false;
      const r = await startOAuth(provider, true);
      if (r.done) toast(`${label}绑定成功`, 'success');
    }
  } catch (e) {
    toast(e.message || `${label}操作失败`, 'error');
  } finally {
    busy.value = false;
  }
}

async function doLogout() {
  open.value = false;
  await logout();
  router.push('/overview').catch(() => {});
}

function onDocClick(e) {
  if (!open.value) return;
  const root = document.querySelector('.usermenu');
  if (root && !root.contains(e.target)) open.value = false;
}
if (typeof document !== 'undefined') document.addEventListener('pointerdown', onDocClick, true);
onBeforeUnmount(() => {
  if (typeof document !== 'undefined') document.removeEventListener('pointerdown', onDocClick, true);
});
</script>

<template>
  <div class="usermenu" :class="{ open }">
    <button type="button" class="tn-capsule user-capsule" :aria-expanded="open" @click="open = !open">
      <span class="uc-avatar">{{ initial }}</span>
      <span class="uc-meta">
        <b>{{ user.displayName || user.username }}</b>
        <em>{{ user.farmName || '未设置农场' }}</em>
      </span>
      <Icon name="chevron-down" :size="12" class="uc-caret" />
    </button>

    <transition name="drop">
      <div v-if="open" class="uc-panel">
        <div class="uc-panel-head">
          <b>{{ user.displayName || user.username }}</b>
          <span>{{ user.roleLabel || '农户' }} · {{ user.username }}</span>
        </div>
        <button type="button" class="uc-item" @click="go('/account')">
          <Icon name="user" :size="14" />个人中心<Icon name="arrow-up-right" :size="12" class="uc-tail" />
        </button>
        <button type="button" class="uc-item" @click="go({ path: '/account', query: { tab: 'password' } })">
          <Icon name="shield" :size="14" />修改密码
        </button>
        <div class="uc-divider"></div>
        <button type="button" class="uc-item" :disabled="busy" @click="toggleBind('QQ')">
          <Icon name="at" :size="14" />{{ boundState.QQ ? '解绑 QQ' : '绑定 QQ' }}
          <span v-if="boundState.QQ" class="uc-bound"><Icon name="check" :size="12" />已绑定</span>
        </button>
        <button type="button" class="uc-item" :disabled="busy" @click="toggleBind('WECHAT')">
          <Icon name="message" :size="14" />{{ boundState.WECHAT ? '解绑微信' : '绑定微信' }}
          <span v-if="boundState.WECHAT" class="uc-bound"><Icon name="check" :size="12" />已绑定</span>
        </button>
        <div class="uc-divider"></div>
        <button type="button" class="uc-item danger" @click="doLogout">
          <Icon name="logout" :size="14" />退出登录
        </button>
      </div>
    </transition>
  </div>
</template>
