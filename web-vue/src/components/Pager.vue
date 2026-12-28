<script setup>
/**
 * 精简分页器：上一页 / 下一页 + 页码 + 总数。
 * 去掉拖拽与橡皮筋等低价值交互，只保留农户和管理员真正需要的翻页动作。
 */
import Icon from './Icon.vue';

const props = defineProps({
  page: { type: Number, default: 1 },
  pages: { type: Number, default: 1 },
  total: { type: Number, default: 0 }
});
const emit = defineEmits(['change']);

function go(next) {
  const target = Math.min(Math.max(1, props.pages || 1), Math.max(1, next));
  if (target !== props.page) emit('change', target);
}
</script>

<template>
  <div class="pager">
    <button type="button" class="pager-btn" :disabled="page <= 1" aria-label="上一页" @click="go(page - 1)">
      <Icon name="chevron-left" :size="15" />
    </button>
    <span class="pager-info">
      <b>{{ page }}</b><em>/ {{ Math.max(1, pages) }}</em>
      <i v-if="total">共 {{ total }} 条</i>
    </span>
    <button type="button" class="pager-btn" :disabled="page >= pages" aria-label="下一页" @click="go(page + 1)">
      <Icon name="chevron-right" :size="15" />
    </button>
  </div>
</template>

<style scoped>
.pager {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}
.pager-btn {
  width: 28px;
  height: 28px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border: 1px solid var(--line-soft);
  border-radius: 8px;
  background: var(--surface-solid);
  color: var(--muted);
  cursor: pointer;
  transition: color 0.16s ease, border-color 0.16s ease;
}
.pager-btn:hover:not(:disabled) {
  color: var(--ink);
  border-color: var(--line);
}
.pager-btn:disabled {
  opacity: 0.4;
  cursor: not-allowed;
}
.pager-info {
  display: inline-flex;
  align-items: baseline;
  gap: 3px;
  font-family: var(--font-num);
  font-size: 11px;
  color: var(--muted);
}
.pager-info b {
  font-size: 13px;
  color: var(--ink);
}
.pager-info em {
  font-style: normal;
  color: var(--faint);
}
.pager-info i {
  margin-left: 6px;
  font-style: normal;
  font-size: 10px;
  color: var(--faint);
}
</style>
