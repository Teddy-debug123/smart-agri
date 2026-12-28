<script setup>
import { ref, reactive, onMounted } from 'vue';
import StatCard from '../components/StatCard.vue';
import Icon from '../components/Icon.vue';
import * as api from '../api';
import { auth } from '../store/auth';
import { useToast } from '../composables/useToast';

const { toast } = useToast();
const products = ref([]);
const orders = ref([]);
const summary = ref({});
const qty = reactive({}); // { productId: 数量 }
const statusText = ['待付款', '已付款', '已发货', '已完成'];

async function loadProducts() {
  try {
    products.value = await api.listProducts();
    products.value.forEach((p) => {
      if (!qty[p.id]) qty[p.id] = 1;
    });
  } catch (e) {
    toast('商品加载失败：' + e.message);
  }
}

async function loadOrders() {
  try {
    orders.value = await api.listOrders(auth.user?.id);
  } catch (e) {
    toast('订单加载失败：' + e.message);
  }
}

async function loadSummary() {
  try {
    summary.value = await api.marketSummary();
  } catch (e) {
    console.warn(e);
  }
}

async function buy(p) {
  try {
    const order = await api.createOrder(p.id, Number(qty[p.id] || 1));
    toast(`下单成功：${order.productName} × ${order.quantity}，合计 ¥${Number(order.amount).toFixed(2)}`);
    await Promise.all([loadProducts(), loadOrders(), loadSummary()]);
  } catch (e) {
    toast('下单失败：' + e.message);
  }
}

onMounted(async () => {
  await Promise.all([loadProducts(), loadOrders(), loadSummary()]);
});
</script>

<template>
  <section>
    <div class="cards">
      <StatCard label="在售商品" icon="box" :value="summary.productCount ?? '-'" unit="个" />
      <StatCard label="累计订单" icon="market" tone="blue" :value="summary.orderCount ?? '-'" unit="单" />
      <StatCard label="累计销售额" icon="money" tone="rose" :value="Number(summary.salesAmount || 0).toFixed(2)" unit="元" />
    </div>

    <div class="panel">
      <h3>在售农产品</h3>
      <div class="prod">
        <div class="item" v-for="p in products" :key="p.id">
          <div class="visual">
            <span>{{ p.unit ? '按' + p.unit + '计价' : '当季现货' }}</span>
            <span class="glyph"><Icon name="leaf" :size="30" /></span>
          </div>
          <div class="body">
            <div class="name">{{ p.name }}</div>
            <div class="price">¥{{ Number(p.price).toFixed(2) }}<small> / {{ p.unit }}</small></div>
            <div class="desc">{{ p.description || '' }}<br />库存：{{ p.stock }}</div>
            <div class="row">
              <input type="number" min="1" v-model="qty[p.id]" />
              <button @click="buy(p)">下单</button>
            </div>
          </div>
        </div>
        <div class="empty" v-if="!products.length">暂无商品</div>
      </div>
    </div>

    <div class="panel">
      <h3>我的订单</h3>
      <table>
        <thead>
          <tr><th>订单号</th><th>商品</th><th>数量</th><th>金额</th><th>状态</th><th>时间</th></tr>
        </thead>
        <tbody>
          <tr v-for="o in orders" :key="o.id">
            <td>{{ o.orderNo }}</td>
            <td>{{ o.productName }}</td>
            <td class="num">{{ o.quantity }}</td>
            <td class="num">¥{{ Number(o.amount).toFixed(2) }}</td>
            <td>{{ statusText[o.status] || o.status }}</td>
            <td>{{ o.createTime }}</td>
          </tr>
          <tr v-if="!orders.length"><td colspan="6" class="empty">暂无订单</td></tr>
        </tbody>
      </table>
    </div>

    <div class="panel" v-if="summary.hotProducts?.length">
      <h3>热销商品</h3>
      <table>
        <thead>
          <tr><th>商品</th><th>销量</th><th>销售额</th></tr>
        </thead>
        <tbody>
          <tr v-for="h in summary.hotProducts" :key="h.name">
            <td>{{ h.name }}</td>
            <td class="num">{{ h.quantity }}</td>
            <td class="num">¥{{ Number(h.amount).toFixed(2) }}</td>
          </tr>
        </tbody>
      </table>
    </div>
  </section>
</template>
