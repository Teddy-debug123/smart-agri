<script setup>
/**
 * 付款方式弹窗：支付宝 / 微信，选完才真正调用付款接口
 */
import { computed, ref, watch } from 'vue';

const props = defineProps({
  open: { type: Boolean, default: false },
  amount: { type: Number, default: 0 },
  count: { type: Number, default: 1 },
  submitting: { type: Boolean, default: false }
});
const emit = defineEmits(['confirm', 'close']);

const METHODS = [
  { value: 'ALIPAY', label: '支付宝', note: '扫码 / 余额支付', mark: '支' },
  { value: 'WECHAT', label: '微信支付', note: '微信扫码或免密支付', mark: '微' }
];

const picked = ref('ALIPAY');
const total = computed(() => Number(props.amount || 0).toFixed(2));

watch(
  () => props.open,
  (open) => {
    if (open) picked.value = 'ALIPAY';
  }
);

function submit() {
  if (props.submitting) return;
  emit('confirm', picked.value);
}
</script>

<template>
  <transition name="dlg">
    <div v-if="open" class="dlg-mask" @click.self="emit('close')">
      <div class="dlg dlg-pay" role="dialog" aria-modal="true" aria-label="选择付款方式">
        <header class="dlg-head">
          <div>
            <span class="dlg-eyebrow">PAYMENT · 收银台</span>
            <h3>选择付款方式</h3>
            <p>共 {{ count }} 张待付款订单</p>
          </div>
          <button type="button" class="dlg-x" aria-label="关闭" @click="emit('close')">×</button>
        </header>

        <div class="dlg-body">
          <div class="pay-amount">
            <small>应付金额</small>
            <b>¥{{ total }}</b>
          </div>

          <div class="pay-list" role="radiogroup" aria-label="付款方式">
            <button
              v-for="m in METHODS"
              :key="m.value"
              type="button"
              class="pay-item"
              :class="[`is-${m.value.toLowerCase()}`, { on: picked === m.value }]"
              role="radio"
              :aria-checked="picked === m.value"
              @click="picked = m.value"
            >
              <span class="pay-mark">{{ m.mark }}</span>
              <span class="pay-text">
                <b>{{ m.label }}</b>
                <small>{{ m.note }}</small>
              </span>
              <span class="pay-radio" aria-hidden="true"></span>
            </button>
          </div>

          <p class="pay-note">演示环境：不接真实支付网关，只记录本次选择的支付方式。</p>
        </div>

        <footer class="dlg-foot">
          <span class="dlg-sum">应付 <b>¥{{ total }}</b></span>
          <button type="button" class="btn ghost" @click="emit('close')">取消</button>
          <button type="button" class="btn primary" :disabled="submitting" @click="submit">
            {{ submitting ? '支付中…' : '确认付款' }}
          </button>
        </footer>
      </div>
    </div>
  </transition>
</template>
