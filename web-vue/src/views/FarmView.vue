<script setup>
import { ref, onMounted } from 'vue';
import * as api from '../api';
import { useToast } from '../composables/useToast';

const { toast } = useToast();
const farms = ref([]);
const batches = ref([]);
const selectedFarm = ref('');
const loading = ref(false);

const farmTypeText = { 1: '大田', 2: '大棚', 3: '果园' };

async function loadFarms() {
  loading.value = true;
  try {
    farms.value = await api.listFarms();
    if (!selectedFarm.value && farms.value.length) {
      selectedFarm.value = farms.value[0].id;
      await loadBatches();
    }
  } catch (e) {
    toast('地块加载失败：' + e.message);
  } finally {
    loading.value = false;
  }
}

async function loadBatches() {
  if (!selectedFarm.value) return;
  try {
    batches.value = await api.listBatches(selectedFarm.value);
  } catch (e) {
    toast('批次加载失败：' + e.message);
  }
}

onMounted(loadFarms);
</script>

<template>
  <section>
    <div class="panel">
      <h3>农场地块</h3>
      <table>
        <thead>
          <tr><th>ID</th><th>地块</th><th>作物</th><th>面积(亩)</th><th>地址</th><th>类型</th></tr>
        </thead>
        <tbody>
          <tr v-for="f in farms" :key="f.id">
            <td class="num">{{ f.id }}</td>
            <td>{{ f.name }}</td>
            <td>{{ f.cropType || '-' }}</td>
            <td class="num">{{ Number(f.area || 0).toFixed(2) }}</td>
            <td>{{ f.address || '-' }}</td>
            <td>{{ farmTypeText[f.farmType] || '-' }}</td>
          </tr>
          <tr v-if="!farms.length"><td colspan="6" class="empty">暂无地块</td></tr>
        </tbody>
      </table>
    </div>

    <div class="panel">
      <h3>种植批次</h3>
      <div class="bar">
        <select v-model="selectedFarm" @change="loadBatches">
          <option v-for="f in farms" :key="f.id" :value="f.id">{{ f.name }}</option>
        </select>
        <button class="ghost" @click="loadBatches">查询批次</button>
      </div>
      <table>
        <thead>
          <tr><th>ID</th><th>作物</th><th>品种</th><th>播种</th><th>预计收获</th><th>预计产量(kg)</th><th>状态</th></tr>
        </thead>
        <tbody>
          <tr v-for="b in batches" :key="b.id">
            <td class="num">{{ b.id }}</td>
            <td>{{ b.cropName }}</td>
            <td>{{ b.variety || '-' }}</td>
            <td>{{ b.plantDate || '-' }}</td>
            <td>{{ b.harvestDate || '-' }}</td>
            <td class="num">{{ b.expectYield || '-' }}</td>
            <td>
              <span class="tag" v-if="b.status === 1">生长中</span>
              <span class="tag gray" v-else>已收获</span>
            </td>
          </tr>
          <tr v-if="!batches.length"><td colspan="7" class="empty">暂无批次</td></tr>
        </tbody>
      </table>
    </div>
  </section>
</template>
