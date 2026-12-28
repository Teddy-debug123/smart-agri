<script setup>
import { ref, onMounted } from 'vue';
import { useRouter } from 'vue-router';
import { login as apiLogin } from '../api';
import { setAuth } from '../store/auth';
import Icon from '../components/Icon.vue';

const router = useRouter();
const form = ref({ username: '', password: '' });
const loading = ref(false);
const error = ref('');

const heroVideo = ref(import.meta.env.VITE_HERO_VIDEO || '');
const heroPoster = '/media/hero-poster.jpg';

async function detectHeroVideo() {
  if (heroVideo.value) return;
  try {
    const res = await fetch('/media/drone-hero.mp4', { method: 'HEAD' });
    // 静态服务器可能把缺失路径回退成 index.html，必须确认真的是视频
    const type = res.headers.get('content-type') || '';
    if (res.ok && type.startsWith('video')) heroVideo.value = '/media/drone-hero.mp4';
  } catch (e) {
    /* 没有视频就用海报图 */
  }
}

async function submit() {
  if (!form.value.username || !form.value.password) {
    error.value = '请输入用户名和密码';
    return;
  }
  loading.value = true;
  error.value = '';
  try {
    const data = await apiLogin(form.value.username, form.value.password);
    setAuth(data.token, data.user);
    router.replace('/overview');
  } catch (e) {
    error.value = '登录失败：' + e.message;
  } finally {
    loading.value = false;
  }
}

onMounted(detectHeroVideo);
</script>

<template>
  <div class="landing">
    <!-- 背景：有 drone-hero.mp4 自动播放视频，没有就用航拍大图缓慢推镜 -->
    <div class="bg">
      <video
        v-if="heroVideo"
        class="bg-media"
        :src="heroVideo"
        :poster="heroPoster"
        autoplay
        muted
        loop
        playsinline
        @error="heroVideo = ''"
      ></video>
      <img v-else class="bg-media" :src="heroPoster" alt="农业无人机喷洒作业" />
    </div>
    <div class="scrim"></div>

    <header class="nav">
      <div class="logo">
        <span class="mark"><Icon name="leaf" :size="18" /></span>
        <b>智慧农业</b>
        <em>SMART AGRI CLOUD</em>
      </div>
      <div class="nav-right">
        <span class="tagline">云端 · 无人化 · 全程可追溯</span>
        <span class="pill">v1.0</span>
      </div>
    </header>

    <div class="stage">
      <h1>智慧农业平台</h1>
      <p class="sub">
        无人机巡田与变量作业、地块级环境监测、设备在线监管串成一条链路，<br />
        从传感器读数到农事决策，全程留痕、随时回溯。
      </p>

      <form class="login-card" @submit.prevent="submit">
        <div class="fields">
          <input v-model.trim="form.username" placeholder="用户名" autocomplete="username" />
          <input v-model="form.password" type="password" placeholder="密码" autocomplete="current-password" />
          <button type="submit" :disabled="loading">{{ loading ? '登录中…' : '立即进入' }}</button>
        </div>
        <p class="error" v-if="error">{{ error }}</p>
      </form>
    </div>
  </div>
</template>

<style scoped>
.landing {
  position: relative;
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  background: #0a1c13;
  color: #fff;
  isolation: isolate;
}

.bg { position: absolute; inset: 0; }
.bg-media {
  width: 100%; height: 100%;
  object-fit: cover;
  display: block;
  transform-origin: 55% 50%;
  animation: bgDrift 30s ease-in-out infinite alternate;
}
.scrim {
  position: absolute; inset: 0;
  background:
    linear-gradient(180deg, rgba(6, 20, 14, 0.55) 0%, rgba(6, 20, 14, 0.2) 22%, rgba(6, 20, 14, 0.34) 62%, rgba(6, 20, 14, 0.72) 100%),
    radial-gradient(900px 620px at 50% 46%, rgba(6, 20, 14, 0.42), rgba(6, 20, 14, 0) 70%);
}

/* 顶部条：白字，压在画面上 */
.nav {
  position: relative; z-index: 2;
  display: flex; align-items: center; justify-content: space-between;
  padding: 20px 44px;
}
.logo { display: flex; align-items: center; gap: 10px; }
.logo .mark {
  width: 30px; height: 30px; border-radius: 8px;
  display: grid; place-items: center;
  background: rgba(255, 255, 255, 0.92);
  color: #0e8b4c;
}
.logo b { font-size: 15px; letter-spacing: 0.06em; font-weight: 600; }
.logo em { font-style: normal; font-size: 10px; letter-spacing: 0.18em; color: rgba(255, 255, 255, 0.5); margin-left: 4px; }
.nav-right { display: flex; align-items: center; gap: 14px; }
.nav-right .tagline { font-size: 11.5px; letter-spacing: 0.14em; color: rgba(255, 255, 255, 0.55); }
.nav-right .pill {
  padding: 3px 10px; border-radius: 20px;
  border: 1px solid rgba(255, 255, 255, 0.28);
  font-size: 11px; color: rgba(255, 255, 255, 0.72);
}

/* 主体：居中大标题 + 一句说明 + 登录条 */
.stage {
  position: relative; z-index: 2;
  flex: 1;
  display: flex; flex-direction: column;
  align-items: center; justify-content: center;
  text-align: center;
  padding: 0 24px 60px;
}
.stage h1 {
  margin: 0;
  font-size: 46px;
  font-weight: 600;
  letter-spacing: 0.02em;
  text-shadow: 0 4px 30px rgba(0, 0, 0, 0.4);
  animation: riseIn 0.7s cubic-bezier(0.22, 0.8, 0.3, 1) 0.06s backwards;
}
.stage .sub {
  margin: 20px 0 0;
  font-size: 14.5px;
  line-height: 2;
  color: rgba(255, 255, 255, 0.78);
  text-shadow: 0 2px 16px rgba(0, 0, 0, 0.35);
  animation: riseIn 0.7s cubic-bezier(0.22, 0.8, 0.3, 1) 0.16s backwards;
}

.login-card {
  margin-top: 40px;
  width: min(600px, 100%);
  padding: 14px 16px 12px;
  border-radius: 14px;
  background: rgba(10, 26, 18, 0.38);
  border: 1px solid rgba(255, 255, 255, 0.22);
  backdrop-filter: blur(14px);
  box-shadow: 0 24px 60px -30px rgba(0, 0, 0, 0.8);
  animation: riseIn 0.7s cubic-bezier(0.22, 0.8, 0.3, 1) 0.26s backwards;
}
.login-card .fields { display: flex; gap: 10px; }
.login-card input {
  flex: 1;
  min-width: 0;
  padding: 12px 14px;
  border-radius: 9px;
  border: 1px solid rgba(255, 255, 255, 0.26);
  background: rgba(255, 255, 255, 0.1);
  color: #fff;
  font-size: 13.5px;
  transition: border-color 0.16s, background 0.16s;
}
.login-card input::placeholder { color: rgba(255, 255, 255, 0.55); }
.login-card input:focus {
  outline: none;
  border-color: rgba(143, 240, 187, 0.8);
  background: rgba(255, 255, 255, 0.16);
}
.login-card button {
  flex: none;
  padding: 12px 26px;
  border: none;
  border-radius: 9px;
  background: #fff;
  color: #0c5c34;
  font-size: 13.5px;
  font-weight: 600;
  letter-spacing: 0.04em;
  cursor: pointer;
  transition: transform 0.16s, box-shadow 0.16s, background 0.16s;
}
.login-card button:hover { transform: translateY(-1px); box-shadow: 0 12px 26px -14px rgba(0, 0, 0, 0.7); }
.login-card button:active { transform: translateY(0); }
.login-card button:disabled { opacity: 0.65; cursor: default; transform: none; }

.login-card .error { margin: 10px 2px 0; font-size: 12.5px; color: #ffb4a8; text-align: left; }

@keyframes bgDrift {
  from { transform: scale(1.02); }
  to   { transform: scale(1.1); }
}
@keyframes riseIn {
  from { opacity: 0; transform: translateY(16px); }
  to   { opacity: 1; transform: none; }
}
@keyframes fadeIn {
  from { opacity: 0; }
  to   { opacity: 1; }
}

@media (max-width: 760px) {
  .nav { padding: 16px 18px; }
  .nav-right .tagline { display: none; }
  .stage h1 { font-size: 30px; }
  .stage .sub { font-size: 13px; }
  .stage .sub br { display: none; }
  .login-card .fields { flex-direction: column; }
  .login-card button { width: 100%; }
}

@media (prefers-reduced-motion: reduce) {
  .bg-media, .stage h1, .stage .sub, .login-card { animation: none !important; }
}
</style>
