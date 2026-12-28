<script setup>
import { ref, onMounted } from 'vue';
import StatusTag from '../components/StatusTag.vue';
import * as api from '../api';
import { useToast } from '../composables/useToast';

const { toast } = useToast();
const farms = ref([]);
const devices = ref([]);
const farmId = ref('');

async function loadFarms() {
  try {
    farms.value = await api.listFarms();
  } catch (e) {
    console.warn(e);
  }
}

async function loadDevices() {
  try {
    devices.value = await api.listDevices(farmId.value || undefined);
  } catch (e) {
    toast('设备加载失败：' + e.message);
  }
}

function farmName(id) {
  return farms.value.find((f) => f.id === id)?.name || '-';
}

async function toggle(device) {
  try {
    await api.updateDeviceStatus(device.id, device.status === 1 ? 0 : 1);
    toast('设备状态已更新');
    await loadDevices();
  } catch (e) {
    toast('更新失败：' + e.message);
  }
}

onMounted(async () => {
  await loadFarms();
  await loadDevices();
});
</script>

<template>
  <section>
    <div class="panel">
      <h3>设备清单</h3>
      <div class="bar">
        <select v-model="farmId" @change="loadDevices">
          <option value="">全部地块</option>
          <option v-for="f in farms" :key="f.id" :value="f.id">{{ f.name }}</option>
        </select>
        <button class="ghost" @click="loadDevices">刷新</button>
        <span class="hint">共 {{ devices.length }} 台，在线 {{ devices.filter(d => d.status === 1).length }} 台</span>
      </div>
      <table>
        <thead>
          <tr><th>编号</th><th>名称</th><th>类型</th><th>地块</th><th>状态</th><th>最近心跳</th><th>操作</th></tr>
        </thead>
        <tbody>
          <tr v-for="d in devices" :key="d.id">
            <td>{{ d.deviceNo }}</td>
            <td>{{ d.name }}</td>
            <td>{{ d.type }}</td>
            <td>{{ farmName(d.farmId) }}</td>
            <td><StatusTag :type="d.status === 1 ? 'online' : 'offline'" /></td>
            <td>{{ d.lastHeartbeat || '-' }}</td>
            <td>
              <button class="ghost" @click="toggle(d)">
                {{ d.status === 1 ? '置离线' : '置在线' }}
              </button>
            </td>
          </tr>
          <tr v-if="!devices.length"><td colspan="7" class="empty">暂无设备</td></tr>
        </tbody>
      </table>
    </div>
  </section>
</template>
