<script setup>
/**
 * 个人中心（AGRI-USER）：账号资料、三方绑定、修改密码、我的农事任务
 */
import { computed, onMounted, ref } from 'vue';
import { useRoute } from 'vue-router';
import PageHead from '../components/PageHead.vue';
import Icon from '../components/Icon.vue';
import * as api from '../api';
import { auth } from '../store/auth';
import { boundState, isLoggedIn, openAuth, refreshProfile, startOAuth } from '../composables/useAuth';
import { toast } from '../composables/useToast';
import { fmtDate } from '../utils/format';

const route = useRoute();
const user = computed(() => auth.user || {});
const initial = computed(() => (user.value.displayName || user.value.username || '农').slice(0, 1));
const tab = ref(route.query.tab === 'password' ? 'password' : 'profile');

const pwd = ref({ oldPassword: '', newPassword: '', confirm: '' });
const saving = ref(false);
const busyProvider = ref('');
const tasks = ref([]);
const tasksLoading = ref(false);

async function loadTasks() {
  if (!isLoggedIn.value) return;
  tasksLoading.value = true;
  try {
    tasks.value = (await api.myFarmTasks(user.value.id)) || [];
  } catch (e) {
    tasks.value = [];
  } finally {
    tasksLoading.value = false;
  }
}

async function toggleBind(provider) {
  if (busyProvider.value) return;
  busyProvider.value = provider;
  const label = provider === 'QQ' ? 'QQ' : '微信';
  try {
    if (boundState.value[provider]) {
      await api.oauthUnbind(provider);
      await refreshProfile();
      toast(`已解绑${label}`, 'info');
    } else {
      const r = await startOAuth(provider, true);
      if (r.done) toast(`${label}绑定成功`, 'success');
    }
  } catch (e) {
    toast(e.message || `${label}操作失败`, 'error');
  } finally {
    busyProvider.value = '';
  }
}

async function submitPassword() {
  if (!pwd.value.oldPassword || !pwd.value.newPassword) {
    toast('请填写原密码与新密码', 'warn');
    return;
  }
  if (pwd.value.newPassword !== pwd.value.confirm) {
    toast('两次输入的新密码不一致', 'warn');
    return;
  }
  saving.value = true;
  try {
    await api.changePassword({ oldPassword: pwd.value.oldPassword, newPassword: pwd.value.newPassword });
    pwd.value = { oldPassword: '', newPassword: '', confirm: '' };
    toast('密码已更新', 'success');
  } catch (e) {
    toast(e.message || '密码修改失败', 'error');
  } finally {
    saving.value = false;
  }
}

async function finish(task) {
  try {
    await api.finishFarmTask(task.id);
    task.status = 1;
    toast('农事任务已完成', 'success');
  } catch (e) {
    toast(e.message, 'error');
  }
}

onMounted(async () => {
  if (isLoggedIn.value) {
    try {
      await refreshProfile();
    } catch (e) { /* 忽略，沿用本地资料 */ }
    await loadTasks();
  }
});
</script>

<template>
  <section class="view account-view">
    <PageHead
      eyebrow="AGRI-USER · ACCOUNT"
      title="个人中心"
      desc="账号资料、QQ / 微信三方绑定与农事任务统一管理，登录态在导航栏全局同步。"
      service="agri-user"
      icon="user"
    >
      <template #meta>
        <span class="meta-chip"><Icon name="shield" :size="13" />{{ user.roleLabel || '游客' }}</span>
        <span class="meta-chip"><Icon name="farm" :size="13" />{{ user.farmName || '未设置农场' }}</span>
      </template>
    </PageHead>

    <div v-if="!isLoggedIn" class="panel account-guest">
      <Icon name="user" :size="30" />
      <h3>当前为游客模式</h3>
      <p>登录后可管理个人资料、绑定 QQ / 微信，并接收胁迫处方与调控预案任务。</p>
      <button type="button" class="btn primary" @click="openAuth('login')">立即登录</button>
    </div>

    <template v-else>
      <div class="account-grid">
        <section class="panel account-card">
          <div class="account-profile">
            <span class="account-avatar">{{ initial }}</span>
            <div>
              <h3>{{ user.displayName || user.username }}</h3>
              <p>{{ user.username }} · {{ user.roleLabel }}</p>
              <small>注册于 {{ fmtDate(user.createTime) }}</small>
            </div>
          </div>
          <dl class="account-kv">
            <div><dt>所属农场</dt><dd>{{ user.farmName || '—' }}</dd></div>
            <div><dt>手机号</dt><dd>{{ user.phone || '—' }}</dd></div>
            <div><dt>真实姓名</dt><dd>{{ user.realName || '—' }}</dd></div>
          </dl>
        </section>

        <section class="panel account-card">
          <div class="panel-head"><div><h3>第三方账号绑定</h3><p>绑定信息持久化于 agri-user · t_user_oauth</p></div></div>
          <div class="bind-row">
            <span class="bind-ico"><Icon name="at" :size="17" /></span>
            <div class="bind-meta">
              <b>QQ</b>
              <small>{{ boundState.QQ ? '已绑定，可使用 QQ 一键登录' : '未绑定' }}</small>
            </div>
            <span v-if="boundState.QQ" class="bind-check"><Icon name="circle-check" :size="15" />已绑定</span>
            <button type="button" class="btn ghost sm" :disabled="!!busyProvider" @click="toggleBind('QQ')">
              {{ boundState.QQ ? '解绑' : '绑定' }}
            </button>
          </div>
          <div class="bind-row">
            <span class="bind-ico"><Icon name="message" :size="17" /></span>
            <div class="bind-meta">
              <b>微信</b>
              <small>{{ boundState.WECHAT ? '已绑定，可使用微信扫码登录' : '未绑定' }}</small>
            </div>
            <span v-if="boundState.WECHAT" class="bind-check"><Icon name="circle-check" :size="15" />已绑定</span>
            <button type="button" class="btn ghost sm" :disabled="!!busyProvider" @click="toggleBind('WECHAT')">
              {{ boundState.WECHAT ? '解绑' : '绑定' }}
            </button>
          </div>
        </section>

        <section ref="passwordCard" class="panel account-card" :class="{ highlight: tab === 'password' }">
          <div class="panel-head"><div><h3>修改密码</h3><p>修改后建议重新登录，刷新令牌随之轮换</p></div></div>
          <form class="account-form" @submit.prevent="submitPassword">
            <label class="field">
              <span>原密码</span>
              <div class="input-wrap"><Icon name="key" :size="15" /><input v-model="pwd.oldPassword" type="password" autocomplete="current-password" /></div>
            </label>
            <label class="field">
              <span>新密码</span>
              <div class="input-wrap"><Icon name="key" :size="15" /><input v-model="pwd.newPassword" type="password" autocomplete="new-password" /></div>
            </label>
            <label class="field">
              <span>确认新密码</span>
              <div class="input-wrap"><Icon name="key" :size="15" /><input v-model="pwd.confirm" type="password" autocomplete="new-password" /></div>
            </label>
            <button type="submit" class="btn primary" :disabled="saving">{{ saving ? '提交中…' : '更新密码' }}</button>
          </form>
        </section>

        <section class="panel account-card tasks">
          <div class="panel-head">
            <div><h3>我的农事任务</h3><p>来自 agri-stress 处方与 agri-env-forecast 预案下发</p></div>
            <button type="button" class="link-btn" @click="loadTasks"><Icon name="refresh" :size="12" />刷新</button>
          </div>
          <div v-if="!tasks.length" class="empty-inline">{{ tasksLoading ? '加载中…' : '暂无农事任务' }}</div>
          <article v-for="t in tasks" :key="t.id" class="farm-task" :class="{ done: t.status === 1 }">
            <div class="ft-main">
              <b>{{ t.title }}</b>
              <small>{{ t.sourceService }} · {{ t.sourceNo }} · {{ fmtDate(t.createTime) }}</small>
            </div>
            <span class="ft-urgency" :class="(t.urgency || 'ROUTINE').toLowerCase()">{{ t.urgency === 'IMMEDIATE' ? '立即' : t.urgency === 'TODAY' ? '今日' : '常规' }}</span>
            <button v-if="t.status !== 1" type="button" class="btn ghost sm" @click="finish(t)"><Icon name="check" :size="12" />完成</button>
            <span v-else class="ft-done"><Icon name="circle-check" :size="14" />已完成</span>
          </article>
        </section>
      </div>
    </template>
  </section>
</template>
