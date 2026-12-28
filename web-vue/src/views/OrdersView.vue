<script setup>
import { ref, computed, onMounted } from 'vue';
import Icon from '../components/Icon.vue';
import * as api from '../api';
import { auth } from '../store/auth';
import { useToast } from '../composables/useToast';

const { toast } = useToast();
const orders = ref([]);
const loading = ref(false);
const filter = ref(-1); // -1 全部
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
const totalAmount = computed(() =>
  shown.value.reduce((s, o) => s + Number(o.amount || 0), 0)
);
const pendingCount = computed(() => orders.value.filter((o) => o.status === 0).length);

function countOf(status) {
  return orders.value.filter((o) => o.status === status).length;
}

async function loadOrders() {
  loading.value = true;
  try {
    orders.value = await api.listOrders(auth.user?.id);
  } catch (e) {
    toast('订单加载失败：' + e.message);
  } finally {
    loading.value = false;
  }
}

onMounted(loadOrders);
</script>

<template>
  <section>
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
        <button class="ghost sm refresh" @click="loadOrders">{{ loading ? '刷新中…' : '刷新' }}</button>
      </div>

      <table v-if="shown.length">
        <thead>
          <tr><th>订单号</th><th>商品</th><th>数量</th><th>金额</th><th>状态</th><th>下单时间</th></tr>
        </thead>
        <tbody>
          <tr v-for="o in shown" :key="o.id">
            <td>{{ o.orderNo }}</td>
            <td>{{ o.productName }}</td>
            <td class="num">{{ o.quantity }}</td>
            <td class="num">¥{{ Number(o.amount).toFixed(2) }}</td>
            <td><span class="status" :class="'s' + o.status">{{ statusText[o.status] || o.status }}</span></td>
            <td>{{ o.createTime }}</td>
          </tr>
        </tbody>
        <tfoot>
          <tr>
            <td colspan="3">本页合计</td>
            <td class="num">¥{{ totalAmount.toFixed(2) }}</td>
            <td colspan="2"></td>
          </tr>
        </tfoot>
      </table>

      <div class="empty" v-else>
        <Icon name="market" :size="34" />
        <p>{{ loading ? '正在加载订单…' : '这里还没有订单' }}</p>
        <button class="ghost" @click="$router.push('/market')">去农品商城下单</button>
      </div>
    </div>
  </section>
</template>
