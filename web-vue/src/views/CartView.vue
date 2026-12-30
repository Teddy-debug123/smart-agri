<script setup>
import { ref, computed, onMounted } from 'vue';
import { useRouter } from 'vue-router';
import Icon from '../components/Icon.vue';
import PageHead from '../components/PageHead.vue';
import ShipDialog from '../components/ShipDialog.vue';
import * as api from '../api';
import { auth } from '../store/auth';
import { useToast } from '../composables/useToast';

const { toast } = useToast();
const router = useRouter();

const cart = ref({ items: [], totalAmount: 0, totalQuantity: 0 });
const selected = ref([]); // 勾选的购物车条目 id
const pending = ref(false);
const shipOpen = ref(false);

/** 勾选的行 */
const selectedItems = computed(() => cart.value.items.filter((i) => selected.value.includes(i.id)));
/** 勾选行的小计相加 —— 就是这次要付的钱 */
const selectedAmount = computed(() =>
  selectedItems.value.reduce((sum, i) => sum + Number(i.amount || 0), 0)
);
const selectedQuantity = computed(() =>
  selectedItems.value.reduce((sum, i) => sum + Number(i.quantity || 0), 0)
);
const allChecked = computed(
  () => cart.value.items.length > 0 && selected.value.length === cart.value.items.length
);
const someOffSale = computed(() => selectedItems.value.some((i) => !i.onSale));

function newRequestId() {
  if (typeof crypto !== 'undefined' && crypto.randomUUID) return crypto.randomUUID();
  return `${Date.now()}-${Math.random().toString(16).slice(2, 10)}`;
}

async function loadCart() {
  try {
    cart.value = await api.listCart(auth.user?.id);
    // 已结算/已删除的条目从勾选里剔掉
    selected.value = selected.value.filter((id) => cart.value.items.some((i) => i.id === id));
  } catch (e) {
    toast('购物车加载失败：' + e.message);
  }
}

function toggle(item) {
  const idx = selected.value.indexOf(item.id);
  if (idx >= 0) selected.value.splice(idx, 1);
  else selected.value.push(item.id);
}

function toggleAll() {
  selected.value = allChecked.value ? [] : cart.value.items.map((i) => i.id);
}

async function step(item, delta) {
  const next = Number(item.quantity) + delta;
  if (next < 1) return;
  try {
    cart.value = await api.updateCartItem(item.id, next, auth.user?.id);
  } catch (e) {
    toast('修改数量失败：' + e.message);
  }
}

async function drop(item) {
  try {
    cart.value = await api.removeCartItem(item.id, auth.user?.id);
    selected.value = selected.value.filter((id) => id !== item.id);
    toast('已移出购物车');
  } catch (e) {
    toast('删除失败：' + e.message);
  }
}

async function clearAll() {
  if (!cart.value.items.length) return;
  try {
    cart.value = await api.clearCart(auth.user?.id);
    selected.value = [];
    toast('购物车已清空');
  } catch (e) {
    toast('清空失败：' + e.message);
  }
}

/** 结算勾选条目：先填收货信息，再提交；一次点击一个幂等键，重复点击/网络重试都不会重复下单 */
function checkout() {
  if (pending.value) return;
  if (!selected.value.length) {
    toast('先勾选要结算的商品');
    return;
  }
  if (someOffSale.value) {
    toast('勾选里有已下架商品，请先移除');
    return;
  }
  shipOpen.value = true;
}

async function confirmShip(receiver) {
  pending.value = true;
  try {
    const r = await api.checkoutCart(auth.user?.id, newRequestId(), selected.value, receiver);
    toast(
      r.replayed
        ? `这批已经结算过了，返回原订单 ${r.orderCount} 张`
        : `结算成功：${r.orderCount} 单，合计 ¥${Number(r.totalAmount).toFixed(2)}`
    );
    selected.value = [];
    shipOpen.value = false;
    await loadCart();
  } catch (e) {
    toast('结算失败：' + e.message);
  } finally {
    pending.value = false;
  }
}

onMounted(loadCart);
</script>

<template>
  <section class="view market-view">
    <PageHead
      eyebrow="CART · IDEMPOTENT CHECKOUT"
      title="购物车"
      service="agri-market"
      icon="market"
    >
      <template #meta>
        <span class="meta-chip"><i class="live-dot"></i>{{ cart.totalQuantity }} 件待结算</span>
        <router-link class="meta-chip" to="/market"><Icon name="market" :size="13" />继续选购</router-link>
        <router-link class="meta-chip" to="/orders"><Icon name="box" :size="13" />我的订单</router-link>
      </template>
    </PageHead>

    <div class="panel">
      <h3>
        购物车
        <span class="hint" v-if="cart.totalQuantity">共 {{ cart.totalQuantity }} 件，小计 ¥{{ Number(cart.totalAmount).toFixed(2) }}</span>
        <router-link class="link-btn" to="/market">继续选购 →</router-link>
      </h3>

      <table v-if="cart.items.length" class="cart-table">
        <thead>
          <tr>
            <th class="check-col">
              <input type="checkbox" :checked="allChecked" @change="toggleAll" />
            </th>
            <th>商品</th>
            <th>单价</th>
            <th>数量</th>
            <th>小计</th>
            <th></th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="i in cart.items" :key="i.id" :class="{ picked: selected.includes(i.id) }">
            <td class="check-col">
              <input type="checkbox" :checked="selected.includes(i.id)" @change="toggle(i)" />
            </td>
            <td>
              {{ i.productName }}
              <small class="off" v-if="!i.onSale">已下架</small>
            </td>
            <td class="num">¥{{ Number(i.price || 0).toFixed(2) }}</td>
            <td>
              <div class="qty-box">
                <button class="btn step-btn" @click="step(i, -1)">−</button>
                <span class="qty">{{ i.quantity }}</span>
                <button class="btn step-btn" @click="step(i, 1)">+</button>
              </div>
            </td>
            <td class="num">¥{{ Number(i.amount || 0).toFixed(2) }}</td>
            <td><button class="btn ghost sm" @click="drop(i)">移除</button></td>
          </tr>
        </tbody>
      </table>

      <div class="empty" v-else>
        <Icon name="box" :size="34" />
        <p>购物车还是空的</p>
        <button class="btn ghost" @click="router.push('/market')">去农品商城逛逛</button>
      </div>

      <div class="cart-foot" v-if="cart.items.length">
        <label class="foot-check">
          <input type="checkbox" :checked="allChecked" @change="toggleAll" />
          全选
        </label>
        <span class="foot-note">已勾选 {{ selectedItems.length }} 类 / {{ selectedQuantity }} 件</span>
        <button class="btn ghost sm" @click="clearAll">清空购物车</button>
        <span class="foot-total">合计 <strong>¥{{ selectedAmount.toFixed(2) }}</strong></span>
        <button class="btn primary" :disabled="pending || !selected.length" @click="checkout">
          {{ pending ? '结算中…' : `结算（${selectedItems.length}）` }}
        </button>
      </div>
    </div>

    <ShipDialog
      :open="shipOpen"
      :amount="selectedAmount"
      :count="selectedItems.length"
      :item-label="selectedItems.map((i) => `${i.productName} × ${i.quantity}`).join('、')"
      :submitting="pending"
      @confirm="confirmShip"
      @close="shipOpen = false"
    />
  </section>
</template>
