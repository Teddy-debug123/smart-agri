<script setup>
/**
 * 收货信息弹窗：立即下单 / 购物车结算前填写收件人、手机号、收货地址
 * 填过的信息存 localStorage，下次自动带出
 */
import { computed, reactive, watch } from 'vue';

const props = defineProps({
  open: { type: Boolean, default: false },
  amount: { type: Number, default: 0 },
  count: { type: Number, default: 1 },
  itemLabel: { type: String, default: '' },
  submitting: { type: Boolean, default: false }
});
const emit = defineEmits(['confirm', 'close']);

const STORAGE_KEY = 'smart-agri-receiver';
const form = reactive({ name: '', phone: '', address: '' });
const errors = reactive({ name: '', phone: '', address: '' });

const total = computed(() => Number(props.amount || 0).toFixed(2));

watch(
  () => props.open,
  (open) => {
    if (!open) return;
    errors.name = errors.phone = errors.address = '';
    try {
      const saved = JSON.parse(localStorage.getItem(STORAGE_KEY) || 'null');
      if (saved) {
        form.name = saved.name || '';
        form.phone = saved.phone || '';
        form.address = saved.address || '';
      }
    } catch (e) {
      /* 本地缓存损坏就忽略，重新填 */
    }
  }
);

function validate() {
  errors.name = form.name ? '' : '请填写收件人姓名';
  if (!form.phone) errors.phone = '请填写手机号';
  else if (!/^1[3-9]\d{9}$/.test(form.phone)) errors.phone = '请填写正确的手机号';
  else errors.phone = '';
  if (!form.address) errors.address = '请填写收货地址';
  else if (form.address.length < 6) errors.address = '地址太短，请写到门牌号或村组';
  else errors.address = '';
  return !errors.name && !errors.phone && !errors.address;
}

function submit() {
  if (props.submitting) return;
  if (!validate()) return;
  const receiver = {
    name: form.name,
    phone: form.phone,
    address: form.address
  };
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(receiver));
  } catch (e) {
    /* 存不了就算了，不影响下单 */
  }
  emit('confirm', receiver);
}
</script>

<template>
  <transition name="dlg">
    <div v-if="open" class="dlg-mask" @click.self="emit('close')">
      <div class="dlg" role="dialog" aria-modal="true" aria-label="填写收货信息">
        <header class="dlg-head">
          <div>
            <span class="dlg-eyebrow">SHIPPING · 收货信息</span>
            <h3>确认收货信息</h3>
            <p v-if="itemLabel">{{ itemLabel }}</p>
          </div>
          <button type="button" class="dlg-x" aria-label="关闭" @click="emit('close')">×</button>
        </header>

        <div class="dlg-body">
          <label class="dlg-field" :class="{ bad: errors.name }">
            <span>收件人</span>
            <input v-model.trim="form.name" maxlength="20" autocomplete="name" />
            <em v-if="errors.name">{{ errors.name }}</em>
          </label>

          <label class="dlg-field" :class="{ bad: errors.phone }">
            <span>手机号</span>
            <input
              v-model.trim="form.phone"
              maxlength="11"
              inputmode="numeric"
              autocomplete="tel"
            />
            <em v-if="errors.phone">{{ errors.phone }}</em>
          </label>

          <label class="dlg-field" :class="{ bad: errors.address }">
            <span>收货地址</span>
            <textarea
              v-model.trim="form.address"
              rows="3"
              maxlength="120"
            ></textarea>
            <em v-if="errors.address">{{ errors.address }}</em>
          </label>
        </div>

        <footer class="dlg-foot">
          <span class="dlg-sum">
            <template v-if="count > 1">{{ count }} 件 · </template>应付 <b>¥{{ total }}</b>
          </span>
          <button type="button" class="btn ghost" @click="emit('close')">取消</button>
          <button type="button" class="btn primary" :disabled="submitting" @click="submit">
            {{ submitting ? '提交中…' : '提交订单' }}
          </button>
        </footer>
      </div>
    </div>
  </transition>
</template>
