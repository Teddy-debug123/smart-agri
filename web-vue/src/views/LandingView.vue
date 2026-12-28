<script setup>
/**
 * 独立着陆页（首页入口）
 * 六帧电影式长滚动：整屏实拍 + 奶油色重型字标 + 极简大写导航，一帧一个视觉主角。
 * - 章节进入视口约三分之一高度时一次性触发动画，非随滚动逐帧释放
 * - 配色在纸面帧上与主控台同源（浅色=奶油纸 / 深色=近黑），照片帧恒用奶油字色
 * - 登录成功后由弹簧遮罩转场进入主控台
 */
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue';
import { useRouter } from 'vue-router';
import Icon from '../components/Icon.vue';
import FrameCover from '../components/landing/FrameCover.vue';
import FramePrinciple from '../components/landing/FramePrinciple.vue';
import FrameSensing from '../components/landing/FrameSensing.vue';
import FrameDiagnose from '../components/landing/FrameDiagnose.vue';
import FrameAct from '../components/landing/FrameAct.vue';
import FrameSystem from '../components/landing/FrameSystem.vue';
import { useScrollChapters } from '../composables/useScrollChapters';
import { auth } from '../store/auth';
import { createManagedSpring, motion, toggleTheme } from '../motion/manager';

const router = useRouter();

const FRAMES = [
  { id: 'cover', nav: '', comp: FrameCover },
  { id: 'principle', nav: 'INTRO', comp: FramePrinciple },
  { id: 'sensing', nav: 'SENSING', comp: FrameSensing },
  { id: 'diagnose', nav: 'DIAGNOSE', comp: FrameDiagnose },
  { id: 'actuation', nav: 'ACT', comp: FrameAct },
  { id: 'system', nav: 'SYSTEM', comp: FrameSystem }
];

const { registerEl, index, ratio, staticMode, goTo } = useScrollChapters(FRAMES.length);

const theme = computed(() => motion.theme);

/* ---------------- 登录成功 → 弹簧遮罩转场 ---------------- */
const exit = ref(0);
const leaving = ref(false);
let exitSpring = null;

function enterConsole() {
  if (leaving.value) return;
  leaving.value = true;
  if (exitSpring) exitSpring.destroy();
  exitSpring = createManagedSpring({
    from: 0,
    to: 1,
    preset: 'smooth',
    onUpdate: (v) => {
      exit.value = v;
    },
    onComplete: () => {
      router.push('/overview').catch(() => {});
    }
  });
}

watch(
  () => auth.token,
  (token) => {
    if (token) enterConsole();
  }
);

onMounted(() => {
  exit.value = 0;
  leaving.value = false;
  if (exitSpring) {
    exitSpring.destroy();
    exitSpring = null;
  }
});

onBeforeUnmount(() => {
  if (exitSpring) exitSpring.destroy();
});
</script>

<template>
  <div class="ld" :class="{ 'ld--static': staticMode }">
    <div class="ld-progress" aria-hidden="true">
      <span :style="{ transform: `scaleX(${ratio.toFixed(4)})` }"></span>
    </div>

    <header class="ld-chrome">
      <button type="button" class="ld-logo" aria-label="回到封面" @click="goTo(0)">AGRI<span>INTELLIGENCE</span></button>

      <nav class="ld-nav" aria-label="章节导航">
        <button
          v-for="(f, i) in FRAMES.slice(1)"
          :key="f.id"
          type="button"
          class="ld-nav-item"
          :class="{ on: index === i + 1 }"
          :aria-current="index === i + 1 ? 'true' : undefined"
          @click="goTo(i + 1)"
        >
          {{ f.nav }}
        </button>
      </nav>

      <div class="ld-tools">
        <button
          type="button"
          class="ld-round"
          :aria-label="theme === 'dark' ? '切换浅色主题' : '切换深色主题'"
          @click="toggleTheme"
        >
          <Icon :name="theme === 'dark' ? 'sun' : 'moon'" :size="15" anim="replace" hover />
        </button>
        <router-link to="/overview" class="ld-console">CONSOLE<i aria-hidden="true"></i></router-link>
      </div>
    </header>

    <main class="ld-flow">
      <section
        v-for="(f, i) in FRAMES"
        :id="`fr-${f.id}`"
        :key="f.id"
        :ref="(el) => registerEl(el, i)"
        class="ld-frame"
        :class="`ld-frame--${f.id}`"
        :aria-label="`${i + 1} / ${FRAMES.length}`"
      >
        <component
          :is="f.comp"
          v-bind="i === 0 ? { exit } : {}"
          @enter="enterConsole"
          @next="goTo(1)"
          @top="goTo(0)"
        />
      </section>
    </main>

    <transition name="ld-veil">
      <div v-if="leaving" class="ld-veil" :style="{ '--exit': exit.toFixed(3) }" aria-hidden="true"></div>
    </transition>
  </div>
</template>