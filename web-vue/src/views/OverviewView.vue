<script setup>
import { ref, computed, onMounted } from 'vue';
import StatCard from '../components/StatCard.vue';
import StatusTag from '../components/StatusTag.vue';
import * as api from '../api';
import { useToast } from '../composables/useToast';

const { toast } = useToast();
const farms = ref([]);
const devices = ref([]);
const records = ref([]);
const summary = ref({});
const loading = ref(false);

const onlineCount = computed(() => devices.value.filter((d) => d.status === 1).length);
const unhandled = computed(() => records.value.filter((r) => r.status === 0).length);
const recent = computed(() => records.value.slice(0, 6));

function deviceStats(farmId) {
  const list = devices.value.filter((d) => d.farmId === farmId);
  return { total: list.length, online: list.filter((d) => d.status === 1).length };
}

async function load() {
  loading.value = true;
  try {
    const [f, d, r, s] = await Promise.all([
      api.listFarms(),
      api.listDevices(),
      api.listRecords(),
      api.marketSummary()
    ]);
    farms.value = f;
    devices.value = d;
    records.value = r;
    summary.value = s;
  } catch (e) {
    toast('数据总览加载失败：' + e.message);
  } finally {
    loading.value = false;
  }
}

onMounted(load);
</script>

<template>
  <section>
    <div class="cards">
      <StatCard label="地块总数" icon="farm" :value="farms.length ? farms.length : '-'" unit="块" />
      <StatCard
        label="设备在线 / 总数"
        icon="device"
        tone="blue"
        :value="devices.length ? `${onlineCount} / ${devices.length}` : '-'"
      />
      <StatCard label="未处理告警" icon="alert" tone="amber" :value="records.length ? unhandled : '-'" unit="条" />
      <StatCard
        label="累计销售额"
        icon="money"
        tone="rose"
        :value="summary.salesAmount != null ? Number(summary.salesAmount).toFixed(2) : '-'"
        unit="元"
      />
    </div>

    <div class="grid2">
      <div class="panel">
        <h3>各地块概况</h3>
        <table>
          <thead>
            <tr><th>地块</th><th>作物</th><th>面积(亩)</th><th>设备</th><th>在线</th></tr>
          </thead>
          <tbody>
            <tr v-for="f in farms" :key="f.id">
              <td>{{ f.name }}</td>
              <td>{{ f.cropType || '-' }}</td>
              <td class="num">{{ Number(f.area || 0).toFixed(2) }}</td>
              <td class="num">{{ deviceStats(f.id).total }}</td>
              <td class="num">{{ deviceStats(f.id).online }}</td>
            </tr>
            <tr v-if="!farms.length"><td colspan="5" class="empty">暂无地块</td></tr>
          </tbody>
        </table>
      </div>

      <div class="panel">
        <h3>最近告警</h3>
        <table>
          <thead>
            <tr><th>时间</th><th>内容</th><th>状态</th></tr>
          </thead>
          <tbody>
            <tr v-for="r in recent" :key="r.id">
              <td>{{ (r.createTime || '').slice(5, 16) }}</td>
              <td>{{ r.content }}</td>
              <td><StatusTag type="status" :status="r.status" /></td>
            </tr>
            <tr v-if="!recent.length"><td colspan="3" class="empty">暂无告警</td></tr>
          </tbody>
        </table>
      </div>
    </div>

    <div class="hint" v-if="summary.productCount">
      商城里在售商品 {{ summary.productCount }} 个，累计订单 {{ summary.orderCount }} 单。
    </div>
  </section>
</template>
