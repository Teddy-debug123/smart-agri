<script setup>
import { computed, onMounted, reactive, ref } from 'vue';
import { useRouter } from 'vue-router';
import PageHead from '../components/PageHead.vue';
import StatCard from '../components/StatCard.vue';
import Icon from '../components/Icon.vue';
import * as api from '../api';
import { auth } from '../store/auth';
import { useToast } from '../composables/useToast';
import { trackTask } from '../composables/useTasks';
import { fmtDate, fmtNum } from '../utils/format';

const { toast } = useToast();
const router = useRouter();

const products = ref([]);
const orders = ref([]);
const cart = ref({ items: [], totalQuantity: 0, totalAmount: 0 });
const summary = ref({});
const loading = ref(true);
const qty = reactive({});
const orderingId = ref(null);
const addingId = ref(null);
let orderSeq = 0;

const buyerId = computed(() => auth.user?.id);
const orderStatusText = { 0: '待处理', 1: '已完成', 2: '已取消' };
const orderStatusTone = { 0: 'warn', 1: 'ok', 2: 'muted' };

const totalSales = computed(() => Number(summary.value.salesAmount || 0));
const orderCount = computed(() => Number(summary.value.orderCount || 0));
const avgOrder = computed(() => (orderCount.value ? totalSales.value / orderCount.value : 0));
const lowStock = computed(() => products.value.filter((p) => Number(p.stock) <= 20).length);
const cartCount = computed(() => Number(cart.value.totalQuantity || 0));

/** 购物车单独加载：agri-market 未升级到购物车版本时不影响商品浏览 */
async function loadCart() {
  try {
    cart.value = await api.listCart(buyerId.value);
  } catch (e) {
    cart.value = { items: [], totalQuantity: 0, totalAmount: 0 };
  }
}

/** 加入购物车：与购物车页共用同一套接口，数量按卡片当前的购买数量 */
async function addCart(p) {
  if (addingId.value) return;
  if (Number(p.stock) <= 0) return toast('该商品暂时缺货', 'warn');
  const quantity = Math.max(1, Math.min(Number(p.stock || 1), Number(qty[p.id]) || 1));
  addingId.value = p.id;
  try {
    cart.value = await api.addToCart(p.id, quantity, buyerId.value);
    toast(`已加入购物车：${p.name} × ${quantity}`, 'success');
  } catch (e) {
    toast('加入购物车失败：' + e.message, 'error');
  } finally {
    addingId.value = null;
  }
}

async function loadAll(showLoading = true) {
  if (showLoading) loading.value = true;
  try {
    const [p, o, s] = await Promise.all([
      api.listProducts(),
      api.listOrders(buyerId.value),
      api.marketSummary()
    ]);
    products.value = (p || []).filter((x) => x.status !== 0);
    orders.value = o || [];
    summary.value = s || {};
    products.value.forEach((item) => {
      if (qty[item.id] === undefined) qty[item.id] = 1;
    });
  } catch (e) {
    toast('商城数据加载失败：' + e.message, 'error');
  } finally {
    if (showLoading) loading.value = false;
  }
}

function refresh() {
  trackTask(
    {
      title: '同步商城商品与订单',
      subtitle: 'agri-market · 库存 / 订单 / 经营概览',
      service: 'agri-market',
      kind: 'sync',
      route: '/market',
      completeMessage: '商城数据已同步'
    },
    async ({ update }) => {
      update(38);
      await loadAll(false);
      update(90);
    }
  )
    .then(() => toast('商城数据已同步', 'success'))
    .catch((e) => toast('同步失败：' + e.message, 'error'));
}

function stepQty(p, delta) {
  const next = Math.max(1, Math.min(Number(p.stock || 1), (Number(qty[p.id]) || 1) + delta));
  qty[p.id] = next;
}

function setQty(p, e) {
  const n = Number(e.target.value);
  qty[p.id] = Number.isFinite(n) ? Math.max(1, Math.min(Number(p.stock || 1), Math.floor(n))) : 1;
}

async function buy(p) {
  if (orderingId.value) return;
  const quantity = Math.max(1, Math.min(Number(p.stock || 1), Number(qty[p.id]) || 1));
  if (Number(p.stock) <= 0) return toast('该商品暂时缺货', 'warn');
  orderingId.value = p.id;
  orderSeq++;
  try {
    const order = await trackTask(
      {
        title: `提交订单 · ${p.name} × ${quantity}`,
        subtitle: `agri-market · 单价 ¥${fmtNum(p.price, 2)}`,
        service: 'agri-market',
        kind: 'market',
        route: '/market',
        steps: ['agri-market · 校验库存与价格', 'agri-market · 生成订单并扣减库存', '本地 · 刷新订单与经营数据'],
        completeMessage: `订单 ${order?.orderNo || ''} 创建成功`
      },
      async ({ update }) => {
        update(30);
        const res = await api.createOrder(p.id, quantity);
        update(72);
        await loadAll(false);
        update(92);
        qty[p.id] = 1;
        return res;
      }
    );
    toast(`下单成功：${p.name} × ${quantity}，订单号 ${order?.orderNo || '—'}`, 'success');
  } catch (e) {
    toast('下单失败：' + e.message, 'error');
  } finally {
    orderingId.value = null;
  }
}

function coverChar(p) {
  return (p.name || '农').trim().slice(0, 1);
}
function coverTone(p, i) {
  const s = String(p.name || '') + (p.id || i);
  let h = 0;
  for (let k = 0; k < s.length; k++) h = (h * 31 + s.charCodeAt(k)) % 997;
  return `tone-${h % 4}`;
}

/** 商品实拍图：按品名匹配 public/goods 下的照片，匹配不上继续用汉字封面兜底 */
const PHOTO_RULES = [
  { re: /种子|种苗|苗/, src: '/goods/cucumber-seeds.jpg' },
  { re: /脆片|果干|苹果干/, src: '/goods/apple-chips.jpg' },
  { re: /礼盒|礼包/, src: '/goods/tomato-gift.jpg' },
  { re: /小番茄|樱桃番茄|圣女果/, src: '/goods/tomato-cherry.jpg' },
  { re: /番茄|西红柿/, src: '/goods/tomato-provence.jpg' },
  { re: /生菜|莴苣|叶菜/, src: '/goods/lettuce.jpg' },
  { re: /黄瓜/, src: '/goods/cucumber-fresh.jpg' },
  { re: /苹果/, src: '/goods/apple-fuji.jpg' }
];
const brokenPhotos = reactive(new Set());

/** key 用来记住哪些图加载失败，失败就退回汉字封面 */
function photoFor(name, key) {
  if (brokenPhotos.has(key)) return '';
  const hit = PHOTO_RULES.find((r) => r.re.test(name || ''));
  return hit ? hit.src : '';
}
function photoOf(p) {
  return photoFor(p?.name, p?.id);
}

onMounted(() => {
  loadAll();
  loadCart();
});
</script>

<template>
  <section class="view market-view">
    <PageHead
      eyebrow="FARM-TO-TABLE MARKET · ORDER FLOW"
      title="农品商城"
      desc="agri-market 承载农场直供商品与订单流转；下单、库存扣减与经营汇总在灵动岛中形成同源任务，完成后粒子弥散并刷新经营看板。"
      service="agri-market"
      icon="market"
    >
      <template #meta>
        <span class="meta-chip"><i class="live-dot"></i>{{ products.length }} 款农场直供在售</span>
        <router-link class="meta-chip" to="/cart"><Icon name="market" :size="13" />购物车 {{ cartCount }} 件</router-link>
        <router-link class="meta-chip" to="/orders"><Icon name="box" :size="13" />我的订单 {{ orders.length }} 单</router-link>
        <span class="meta-chip"><Icon name="money" :size="13" />累计销售 ¥{{ fmtNum(totalSales, 2) }}</span>
      </template>
      <template #actions>
        <button type="button" class="btn ghost" @click="refresh"><Icon name="refresh" :size="15" />同步商城数据</button>
      </template>
    </PageHead>

    <div class="cards cards-4">
      <StatCard label="在售商品" icon="box" :value="products.length" unit="款" :sub="`${lowStock} 款库存低于 20 件`" :delay="0" />
      <StatCard label="累计订单" icon="market" tone="blue" :value="orderCount" unit="单" :sub="`当前账号订单 ${orders.length} 单`" :delay="50" />
      <StatCard label="累计销售额" icon="money" tone="rose" :value="fmtNum(totalSales, 2)" unit="元" :sub="`热销 TOP：${summary.hotProducts?.[0]?.name || '—'}`" :delay="100" />
      <StatCard label="平均客单价" icon="gauge" tone="amber" :value="fmtNum(avgOrder, 2)" unit="元" :sub="`累计销售 ${orderCount} 单测算`" :delay="150" />
    </div>

    <div class="market-grid">
      <div class="product-grid" :class="{ 'is-loading': loading }">
        <article
          v-for="(p, i) in products"
          :key="p.id"
          class="product-card"
          v-spring-reveal="{ delay: i * 45, y: 16, scale: 0.98 }"
          v-spring-hover="{ y: -4, scale: 1.012 }"
        >
          <div class="pc-cover" :class="[coverTone(p, i), { 'has-photo': photoOf(p) }]">
            <img
              v-if="photoOf(p)"
              class="pc-photo"
              :src="photoOf(p)"
              :alt="p.name"
              loading="lazy"
              @error="brokenPhotos.add(p.id)"
            />
            <span class="pc-cover-pattern" aria-hidden="true"></span>
            <span class="pc-cover-char">{{ coverChar(p) }}</span>
            <span class="pc-cover-tag"><Icon name="leaf" :size="12" /> 农场直供</span>
            <span class="pc-cover-stock" :class="{ low: Number(p.stock) <= 20 }">库存 {{ p.stock }} {{ p.unit }}</span>
          </div>
          <div class="product-body">
            <div class="pb-head">
              <h4>{{ p.name }}</h4>
              <span class="pb-id">#{{ p.id }}</span>
            </div>
            <p class="pb-desc">{{ p.description || '来自数字农业基地的当季直供农品。' }}</p>
            <div class="pb-meta">
              <span><Icon name="layers" :size="12" />地块 #{{ p.farmId }}</span>
              <span><Icon name="history" :size="12" />批次 #{{ p.batchId ?? '—' }}</span>
            </div>
            <div class="pb-buy">
              <div class="pb-price">
                <small>¥</small><b>{{ fmtNum(p.price, 2) }}</b><em>/ {{ p.unit }}</em>
              </div>
              <div class="qty-ctrl" role="group" aria-label="购买数量">
                <button type="button" class="qty-btn" :disabled="(qty[p.id] || 1) <= 1" aria-label="减少数量" @click="stepQty(p, -1)">
                  <Icon name="minus" :size="13" />
                </button>
                <input
                  class="qty-input"
                  type="number"
                  min="1"
                  :max="p.stock"
                  :value="qty[p.id] || 1"
                  aria-label="购买数量"
                  @change="setQty(p, $event)"
                />
                <button type="button" class="qty-btn" :disabled="(qty[p.id] || 1) >= Number(p.stock)" aria-label="增加数量" @click="stepQty(p, 1)">
                  <Icon name="plus" :size="13" />
                </button>
              </div>
              <div class="pb-actions">
                <button type="button" class="btn primary sm buy-btn" :disabled="orderingId === p.id || Number(p.stock) <= 0" @click="buy(p)">
                  <Icon name="market" :size="14" /> {{ orderingId === p.id ? '下单中…' : '立即下单' }}
                </button>
                <button
                  type="button"
                  class="btn ghost sm cart-btn"
                  :disabled="addingId === p.id || Number(p.stock) <= 0"
                  @click="addCart(p)"
                >
                  <Icon name="plus" :size="13" /> {{ addingId === p.id ? '加入中…' : '加入购物车' }}
                </button>
              </div>
            </div>
          </div>
        </article>
        <div v-if="!products.length && !loading" class="empty-state span-all">
          <Icon name="market" :size="26" />
          <p>暂无可售农品</p>
        </div>
      </div>

      <aside class="orders-wrap">
        <div class="panel orders-panel" v-spring-reveal="{ delay: 120, y: 16 }">
          <div class="panel-head">
            <div>
              <h3>我的订单</h3>
              <p>新订单会以弹簧入场追加到列表顶部。</p>
            </div>
            <span class="panel-chip">{{ orders.length }} 单</span>
          </div>
          <div class="panel-more">
            <router-link class="link-btn" to="/orders">我的订单</router-link>
            <router-link class="link-btn" to="/cart">去购物车结算</router-link>
          </div>
          <div class="order-list">
            <article
              v-for="(o, i) in orders"
              :key="o.id"
              class="order-card"
              v-spring-reveal="{ delay: Math.min(i, 5) * 38, y: 12, scale: 0.985 }"
            >
              <div class="oc-head">
                <span class="oc-no">{{ o.orderNo }}</span>
                <span class="oc-status" :class="`is-${orderStatusTone[o.status] || 'muted'}`"><i></i>{{ orderStatusText[o.status] || '处理中' }}</span>
              </div>
              <div class="oc-body">
                <span class="oc-char" :class="{ 'has-photo': photoFor(o.productName, 'o' + o.id) }">
                  <img
                    v-if="photoFor(o.productName, 'o' + o.id)"
                    :src="photoFor(o.productName, 'o' + o.id)"
                    :alt="o.productName"
                    loading="lazy"
                    @error="brokenPhotos.add('o' + o.id)"
                  />
                  <template v-else>{{ (o.productName || '农').slice(0, 1) }}</template>
                </span>
                <div class="oc-info">
                  <b>{{ o.productName }}</b>
                  <small>{{ o.quantity }} 件 · {{ fmtDate(o.createTime) }}</small>
                </div>
                <span class="oc-amount">¥{{ fmtNum(o.amount, 2) }}</span>
              </div>
            </article>
            <div v-if="!orders.length" class="empty-state small">
              <Icon name="box" :size="22" />
              <p>还没有订单，挑一件当季农品试试。</p>
            </div>
          </div>
        </div>

        <div class="panel hot-panel" v-spring-reveal="{ delay: 160, y: 16 }">
          <div class="panel-head">
            <div>
              <h3>热销农品 TOP</h3>
              <p>按成交额排序的当季单品。</p>
            </div>
          </div>
          <ol class="hot-list">
            <li v-for="(h, i) in summary.hotProducts || []" :key="h.name">
              <span class="hot-rank">{{ String(i + 1).padStart(2, '0') }}</span>
              <div class="hot-info">
                <b>{{ h.name }}</b>
                <small>成交 {{ h.quantity }} 件</small>
              </div>
              <span class="hot-amount">¥{{ fmtNum(h.amount, 2) }}</span>
              <span class="hot-bar" aria-hidden="true"><i :style="{ width: `${Math.max(12, (Number(h.amount) / Number(summary.hotProducts?.[0]?.amount || 1)) * 100)}%` }"></i></span>
            </li>
            <li v-if="!(summary.hotProducts || []).length" class="empty-inline">暂无成交数据</li>
          </ol>
        </div>
      </aside>
    </div>
  </section>
</template>
