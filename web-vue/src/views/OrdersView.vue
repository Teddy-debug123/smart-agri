<script setup>
import { ref, computed, onMounted } from 'vue';
import Icon from '../components/Icon.vue';
import PageHead from '../components/PageHead.vue';
import PayDialog from '../components/PayDialog.vue';
import * as api from '../api';
import { auth } from '../store/auth';
import { useToast } from '../composables/useToast';

const { toast } = useToast();
const orders = ref([]);
const loading = ref(false);
const paying = ref(false);
const filter = ref(-1); // -1 全部
const selected = ref([]); // 勾选的待付款订单 id
const payOpen = ref(false);
const payIds = ref([]);
const payAmount = ref(0);
const payLabel = { ALIPAY: '支付宝', WECHAT: '微信支付' };
const statusText = ['待付款', '已付款', '已发货', '已完成'];

const tabs = [
  { value: -1, label: '全部' },
  { value: 0, label: '待付款' },
  { value: 1, label: '已付款' },
  { value: 2, label: '已发货' },
  { value: 3, label: '已完成' }
];

const shown = computed(() =>
  filter.value === -1 ? orders.value : orders.value.filter((o) => o.status === filter.value)
);
const shownAmount = computed(() => shown.value.reduce((s, o) => s + Number(o.amount || 0), 0));
const payableInShown = computed(() => shown.value.filter((o) => o.status === 0));
const selectedOrders = computed(() => orders.value.filter((o) => selected.value.includes(o.id)));
const selectedAmount = computed(() =>
  selectedOrders.value.reduce((s, o) => s + Number(o.amount || 0), 0)
);
const allPayableChecked = computed(
  () => payableInShown.value.length > 0 && selected.value.length === payableInShown.value.length
);
const pendingCount = computed(() => orders.value.filter((o) => o.status === 0).length);

function countOf(status) {
  return orders.value.filter((o) => o.status === status).length;
}

function toggle(o) {
  if (o.status !== 0) return;
  const i = selected.value.indexOf(o.id);
  if (i >= 0) selected.value.splice(i, 1);
  else selected.value.push(o.id);
}

/** 只勾当前筛选里看得到的待付款单，避免误付看不见的 */
function toggleAllPayable() {
  if (allPayableChecked.value) {
    const visible = new Set(payableInShown.value.map((o) => o.id));
    selected.value = selected.value.filter((id) => !visible.has(id));
  } else {
    selected.value = Array.from(new Set([...selected.value, ...payableInShown.value.map((o) => o.id)]));
  }
}

async function loadOrders() {
  loading.value = true;
  try {
    orders.value = await api.listOrders(auth.user?.id);
    selected.value = selected.value.filter((id) => orders.value.some((o) => o.id === id && o.status === 0));
  } catch (e) {
    toast('订单加载失败：' + e.message);
  } finally {
    loading.value = false;
  }
}

/** 点付款先弹收银台选支付方式，选定后才真正调用付款接口 */
function pay(ids) {
  if (paying.value) return;
  if (!ids.length) {
    toast('先勾选要付款的订单');
    return;
  }
  payIds.value = ids;
  payAmount.value = orders.value
    .filter((o) => ids.includes(o.id))
    .reduce((s, o) => s + Number(o.amount || 0), 0);
  payOpen.value = true;
}

async function confirmPay(method) {
  const ids = payIds.value;
  if (!ids.length) return;
  paying.value = true;
  try {
    const r = await api.payOrders(auth.user?.id, ids, method);
    const label = method === 'WECHAT' ? '微信支付' : '支付宝';
    toast(r.paidCount ? `${label}·${r.message}，合计 ¥${Number(r.amount).toFixed(2)}` : r.message);
    selected.value = [];
    payOpen.value = false;
    await loadOrders();
  } catch (e) {
    toast('付款失败：' + e.message);
  } finally {
    paying.value = false;
  }
}

onMounted(loadOrders);
</script>

<template>
  <section class="view market-view">
    <PageHead
      eyebrow="ORDERS · PAY IN BATCH"
      title="我的订单"
      service="agri-market"
      icon="box"
    >
      <template #meta>
        <span class="meta-chip"><i class="live-dot"></i>{{ orders.length }} 单</span>
        <span class="meta-chip"><Icon name="warning" :size="13" />待付款 {{ pendingCount }} 单</span>
        <router-link class="meta-chip" to="/cart"><Icon name="market" :size="13" />购物车</router-link>
      </template>
    </PageHead>

    <div class="panel">
      <h3>
        我的订单
        <span class="hint" v-if="orders.length">共 {{ orders.length }} 单，待付款 {{ pendingCount }} 单</span>
        <router-link class="link-btn" to="/market">继续选购 →</router-link>
      </h3>

      <div class="tabs">
        <button
          v-for="t in tabs"
          :key="t.value"
          class="tab"
          :class="{ on: filter === t.value }"
          @click="filter = t.value"
        >
          {{ t.label }}
          <em v-if="t.value === -1">{{ orders.length }}</em>
          <em v-else>{{ countOf(t.value) }}</em>
        </button>
        <button class="btn ghost sm refresh" @click="loadOrders">{{ loading ? '刷新中…' : '刷新' }}</button>
      </div>

      <table v-if="shown.length" class="order-table">
        <thead>
          <tr>
            <th class="check-col">
              <input
                type="checkbox"
                :checked="allPayableChecked"
                :disabled="!payableInShown.length"
                title="勾选本页全部待付款订单"
                @change="toggleAllPayable"
              />
            </th>
            <th>订单号</th><th>商品</th><th>数量</th><th>金额</th><th>状态</th><th>下单时间</th><th></th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="o in shown" :key="o.id" :class="{ picked: selected.includes(o.id) }">
            <td class="check-col">
              <input
                type="checkbox"
                :checked="selected.includes(o.id)"
                :disabled="o.status !== 0"
                @change="toggle(o)"
              />
            </td>
            <td>{{ o.orderNo }}</td>
            <td>
              {{ o.productName }}
              <small v-if="o.receiverName" class="recv" :title="o.receiverAddress">
                {{ o.receiverName }} · {{ o.receiverPhone }}
              </small>
            </td>
            <td class="num">{{ o.quantity }}</td>
            <td class="num">¥{{ Number(o.amount).toFixed(2) }}</td>
            <td>
              <span class="status" :class="'s' + o.status">{{ statusText[o.status] || o.status }}</span>
              <em v-if="o.payMethod" class="pay-way" :class="`is-${String(o.payMethod).toLowerCase()}`">
                {{ payLabel[o.payMethod] || o.payMethod }}
              </em>
            </td>
            <td>{{ o.createTime }}</td>
            <td>
              <button v-if="o.status === 0" class="btn sm pay-btn" :disabled="paying" @click="pay([o.id])">付款</button>
              <span v-else class="muted-txt">—</span>
            </td>
          </tr>
        </tbody>
        <tfoot>
          <tr>
            <td colspan="4">本页订单金额（含待付款）</td>
            <td class="num">¥{{ shownAmount.toFixed(2) }}</td>
            <td colspan="3"></td>
          </tr>
        </tfoot>
      </table>

      <div class="cart-foot" v-if="shown.length">
        <label class="foot-check">
          <input
            type="checkbox"
            :checked="allPayableChecked"
            :disabled="!payableInShown.length"
            @change="toggleAllPayable"
          />
          全选待付款
        </label>
        <span class="foot-note">已勾选 {{ selectedOrders.length }} 单</span>
        <span class="foot-total">应付 <strong>¥{{ selectedAmount.toFixed(2) }}</strong></span>
        <button :disabled="paying || !selected.length" @click="pay(selected)">
          {{ paying ? '支付中…' : `立即付款（${selectedOrders.length}）` }}
        </button>
      </div>

      <div class="empty" v-else>
        <Icon name="market" :size="34" />
        <p>{{ loading ? '正在加载订单…' : '这里还没有订单' }}</p>
        <button class="btn ghost" @click="$router.push('/market')">去农品商城下单</button>
      </div>
    </div>

    <PayDialog
      :open="payOpen"
      :amount="payAmount"
      :count="payIds.length"
      :submitting="paying"
      @confirm="confirmPay"
      @close="payOpen = false"
    />
  </section>
</template>
