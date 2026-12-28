<script setup>
import { ref, onMounted } from 'vue';
import LineChart from '../components/LineChart.vue';
import * as api from '../api';
import { useToast } from '../composables/useToast';

const { toast } = useToast();
const farms = ref([]);
const farmId = ref('');
const metric = ref('温度');
const metrics = ['温度', '湿度', '土壤湿度', '光照', 'CO2', '土壤pH'];
const latest = ref([]);
const daily = ref([]);
const summary = ref([]);

async function loadFarms() {
  try {
    farms.value = await api.listFarms();
    if (!farmId.value && farms.value.length) {
      farmId.value = farms.value[0].id;
      await loadData();
    }
  } catch (e) {
    toast('地块加载失败：' + e.message);
  }
}

async function loadData() {
  if (!farmId.value) return;
  try {
    const [l, d, s] = await Promise.all([
      api.latestData(farmId.value),
      api.dailyAvg(farmId.value, metric.value, 7),
      api.dataSummary(farmId.value)
    ]);
    latest.value = l;
    daily.value = d;
    summary.value = s;
  } catch (e) {
    toast('数据加载失败：' + e.message);
  }
}

onMounted(loadFarms);
</script>

<template>
  <section>
    <div class="panel">
      <h3>实时环境数据</h3>
      <div class="bar">
        <select v-model="farmId" @change="loadData">
          <option v-for="f in farms" :key="f.id" :value="f.id">{{ f.name }}</option>
        </select>
        <select v-model="metric" @change="loadData">
          <option v-for="m in metrics" :key="m" :value="m">{{ m }}</option>
        </select>
        <button class="ghost" @click="loadData">查询</button>
      </div>

      <table style="margin-bottom:8px">
        <thead>
          <tr><th>指标</th><th>数值</th><th>采集设备</th><th>采集时间</th></tr>
        </thead>
        <tbody>
          <tr v-for="d in latest" :key="d.metric">
            <td>{{ d.metric }}</td>
            <td class="num">{{ d.value }} {{ d.unit || '' }}</td>
            <td>{{ d.deviceNo }}</td>
            <td>{{ d.collectTime }}</td>
          </tr>
          <tr v-if="!latest.length"><td colspan="4" class="empty">暂无数据</td></tr>
        </tbody>
      </table>

      <h3 style="margin-top:18px">近 7 日日均变化</h3>
      <LineChart :points="daily" :metric="metric" />
    </div>

    <div class="panel">
      <h3>指标统计（{{ metric }} 等各指标）</h3>
      <table>
        <thead>
          <tr><th>指标</th><th>平均值</th><th>最小值</th><th>最大值</th><th>样本数</th></tr>
        </thead>
        <tbody>
          <tr v-for="s in summary" :key="s.metric">
            <td>{{ s.metric }}</td>
            <td class="num">{{ s.avgValue }}</td>
            <td class="num">{{ s.minValue }}</td>
            <td class="num">{{ s.maxValue }}</td>
            <td class="num">{{ s.total }}</td>
          </tr>
          <tr v-if="!summary.length"><td colspan="5" class="empty">暂无统计数据</td></tr>
        </tbody>
      </table>
    </div>
  </section>
</template>
