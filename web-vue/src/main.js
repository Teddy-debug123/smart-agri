import { createApp } from 'vue';
import App from './App.vue';
import { router } from './router';
import { initMotion } from './motion/manager';
import { vSpringReveal, vSpringHover, vMorphTarget } from './motion/directives';
import './styles/main.css';
import './styles/motion.css';
import './styles/views-dashboard.css';
import './styles/views-ops.css';
import './styles/views-system.css';
import './styles/views-env.css';
import './styles/views-nav.css';
// 着陆页样式最后加载：独立视觉语言，避免被主控台同名类覆盖
import './styles/landing.css';

// 先初始化统一动效调度中心，再挂载应用，确保首屏动画也读取同一套参数
initMotion();

const app = createApp(App);
app.use(router);
app.directive('spring-reveal', vSpringReveal);
app.directive('spring-hover', vSpringHover);
app.directive('morph-target', vMorphTarget);
app.mount('#app');
