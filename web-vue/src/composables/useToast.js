import { reactive } from 'vue';
import { notify } from './useTasks';

// 兼容旧调用方式：所有轻提示统一收口到导航栏灵动岛胶囊，不再使用右下角浮层
const state = reactive({ message: '', visible: false });

/**
 * @param {string} message 提示内容
 * @param {'success'|'warn'|'error'|'info'} [kind] 状态语义
 */
export function toast(message, kind = 'success') {
  state.message = message;
  state.visible = true;
  notify(message, kind);
  setTimeout(() => {
    if (state.message === message) state.visible = false;
  }, 2600);
}

export function useToast() {
  return { state, toast };
}
