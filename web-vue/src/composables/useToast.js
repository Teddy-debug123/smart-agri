import { reactive } from 'vue';

// 全局唯一的一条提示，任意组件 import 后直接 toast('...')
const state = reactive({ message: '', visible: false });
let timer = null;

export function toast(message) {
  state.message = message;
  state.visible = true;
  clearTimeout(timer);
  timer = setTimeout(() => (state.visible = false), 2200);
}

export function useToast() {
  return { state, toast };
}
