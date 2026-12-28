<script setup>
import { computed, onMounted, ref } from 'vue';
import PageHead from '../components/PageHead.vue';
import StatCard from '../components/StatCard.vue';
import LiquidGlass from '../components/LiquidGlass.vue';
import SegmentedControl from '../components/SegmentedControl.vue';
import StatusTag from '../components/StatusTag.vue';
import DismissPanel from '../components/DismissPanel.vue';
import Icon from '../components/Icon.vue';
import * as api from '../api';
import { useToast } from '../composables/useToast';
import { trackTask } from '../composables/useTasks';
import { fmtDate } from '../utils/format';

const { toast } = useToast();
const farms = ref([]);
const devices = ref([]);
const farmId = ref('');
const statusFilter = ref('all');
const loading = ref(true);
const refreshedAt = ref('');
const selectedId = ref(null);
const drawerOpen = ref(false);

const statusOptions = [
  { value: 'all', label: '全部' },
  { value: 'online', label: '在线' },
  { value: 'offline', label: '离线' }
];

const TYPE_META = {
  TEMP_HUMI: { icon: 'thermometer', label: '温湿度传感器' },
  SOIL_MOIST: { icon: 'drop', label: '土壤湿度传感器' },
  LIGHT: { icon: 'sun', label: '光照传感器' },
  CO2: { icon: 'wind', label: 'CO₂ 传感器' },
  IRRIGATION: { icon: 'zap', label: '水肥一体机' },
  FAN: { icon: 'wind', label: '环流风机' }
};
const typeMeta = (t) => TYPE_META[t] || { icon: 'cpu', label: t || '通用设备' };

const onlineCount = computed(() => devices.value.filter((d) => d.status === 1).length);
const offlineCount = computed(() => devices.value.length - onlineCount.value);
const onlinePct = computed(() => (devices.value.length ? Math.round((onlineCount.value / devices.value.length) * 100) : 0));
const typeCount = computed(() => new Set(devices.value.map((d) => d.type).filter(Boolean)).size);
const filtered = computed(() => {
  if (statusFilter.value === 'online') return devices.value.filter((d) => d.status === 1);
  if (statusFilter.value === 'offline') return devices.value.filter((d) => d.status === 0);
  return devices.value;
});
const selected = computed(() => devices.value.find((d) => d.id === selectedId.value) || null);

function farmName(id) {
  return farms.value.find((f) => f.id === id)?.name || `地块/农场 #${id}`;
}

async function loadFarms() {
  try {
    farms.value = (await api.listFarms()) || [];
  } catch (e) {
    console.warn(e);
  }
}

async function loadDevices(showLoading = true) {
  if (showLoading) loading.value = true;
  try {
    devices.value = (await api.listDevices(farmId.value || undefined)) || [];
    refreshedAt.value = fmtDate(new Date().toISOString());
    if (selectedId.value && !devices.value.some((d) => d.id === selectedId.value)) {
      selectedId.value = null;
      drawerOpen.value = false;
    }
  } catch (e) {
    toast('设备加载失败：' + e.message, 'error');
  } finally {
    if (showLoading) loading.value = false;
  }
}

function refresh() {
  trackTask(
    {
      title: '同步设备在线状态',
      subtitle: farmId.value ? farmName(farmId.value) : '全部地块',
      service: 'agri-device',
      kind: 'sync',
      route: '/device',
      completeMessage: '设备状态已刷新'
    },
    async ({ update }) => {
      update(42);
      await loadFarms();
      await loadDevices(false);
      update(92);
    }
  )
    .then(() => toast('设备状态已刷新', 'success'))
    .catch((e) => toast('刷新失败：' + e.message, 'error'));
}

async function toggle(device) {
  if (!device) return;
  const next = device.status === 1 ? 0 : 1;
  try {
    await trackTask(
      {
        title: `${next === 1 ? '上线' : '下线'}设备 · ${device.deviceNo}`,
        subtitle: `${device.name} · ${farmName(device.farmId)}`,
        service: 'agri-device',
        kind: 'sync',
        route: '/device',
        steps: ['agri-device · 写入设备状态', 'agri-device · 刷新在线统计', '本地 · 联动状态灯'],
        completeMessage: `设备已置为${next === 1 ? '在线' : '离线'}`
      },
      async ({ update }) => {
        update(44);
        await api.updateDeviceStatus(device.id, next);
        update(78);
        await loadDevices(false);
        update(94);
      }
    );
    toast(`${device.deviceNo} 已${next === 1 ? '上线' : '下线'}`, next === 1 ? 'success' : 'warn');
  } catch (e) {
    toast('更新失败：' + e.message, 'error');
  }
}

async function sendHeartbeat(device) {
  if (!device) return;
  try {
    await trackTask(
      {
        title: `心跳上报 · ${device.deviceNo}`,
        subtitle: device.name,
        service: 'agri-device',
        kind: 'sync',
        route: '/device',
        steps: ['agri-device · 校验设备编码', 'agri-device · 刷新 lastHeartbeat', '本地 · 更新设备卡片'],
        completeMessage: '心跳已刷新'
      },
      async ({ update }) => {
        update(38);
        await api.heartbeat(device.deviceNo);
        update(76);
        await loadDevices(false);
        update(94);
      }
    );
    toast(`${device.deviceNo} 心跳已上报`, 'success');
  } catch (e) {
    toast('心跳上报失败：' + e.message, 'error');
  }
}

function openDetail(d) {
  selectedId.value = d.id;
  drawerOpen.value = true;
}

function onFarmChange() {
  loadDevices();
}

onMounted(async () => {
  await loadFarms();
  await loadDevices();
});
</script>

<template>
  <section class="view device-view">
    <PageHead
      eyebrow="DEVICE FLEET · HEARTBEAT & STATUS"
      title="设备监管"
      desc="agri-device 统一管理传感器、水肥一体机与环流风机等设备台账、在线状态与心跳时间，为环境感知提供可信数据源。"
      service="agri-device"
      icon="device"
    >
      <template #meta>
        <span class="meta-chip"><i class="live-dot"></i>{{ onlineCount }} / {{ devices.length }} 台在线</span>
        <span class="meta-chip"><Icon name="clock" :size="13" />刷新于 {{ refreshedAt || '—' }}</span>
        <span class="meta-chip"><Icon name="cpu" :size="13" />{{ typeCount }} 类设备</span>
      </template>
      <template #actions>
        <button type="button" class="btn ghost" @click="refresh"><Icon name="refresh" :size="15" />同步状态</button>
      </template>
    </PageHead>

    <div class="cards cards-4">
      <StatCard label="设备总数" icon="device" :value="devices.length" unit="台" :sub="`覆盖 ${new Set(devices.map((d) => d.farmId)).size} 个地块/农场`" :delay="0" />
      <StatCard label="在线设备" icon="wifi" tone="blue" :value="onlineCount" unit="台" :progress="onlinePct" :stage="onlinePct >= 70 ? 'complete' : 'warn'" :sub="`在线率 ${onlinePct}%`" :delay="50" />
      <StatCard label="离线设备" icon="warning" tone="amber" :value="offlineCount" unit="台" :progress="devices.length ? Math.round((offlineCount / devices.length) * 100) : 0" :stage="offlineCount ? 'warn' : 'complete'" :sub="offlineCount ? '建议下发心跳或现场巡检' : '全部设备心跳正常'" :delay="100" />
      <StatCard label="设备类型" icon="cpu" tone="rose" :value="typeCount" unit="类" sub="传感器 / 执行器 / 水肥设备" :delay="150" />
    </div>

    <LiquidGlass variant="panel" :radius="18" :deform="0.55" class="filter-bar device-filter">
      <div class="filter-inner">
        <label class="inline-select">
          <span><Icon name="map-pin" :size="14" /> 所属地块</span>
          <select v-model="farmId" @change="onFarmChange">
            <option value="">全部地块</option>
            <option v-for="f in farms" :key="f.id" :value="f.id">{{ f.name }}</option>
          </select>
        </label>
        <SegmentedControl v-model="statusFilter" :options="statusOptions" size="sm" aria-label="设备状态筛选" />
        <span class="filter-count">当前展示 {{ filtered.length }} 台</span>
      </div>
    </LiquidGlass>

    <div class="device-grid" :class="{ 'is-loading': loading }">
      <article
        v-for="(d, i) in filtered"
        :key="d.id"
        class="device-card"
        :class="{ offline: d.status !== 1, active: selectedId === d.id && drawerOpen }"
        v-spring-reveal="{ delay: i * 36, y: 14, scale: 0.98 }"
        v-spring-hover="{ y: -3, scale: 1.012 }"
        tabindex="0"
        role="button"
        @click="openDetail(d)"
        @keydown.enter="openDetail(d)"
      >
        <div class="dc-head">
          <span class="dc-ico" :class="{ on: d.status === 1 }">
            <Icon :name="typeMeta(d.type).icon" :size="19" anim="pulse" :active="d.status === 1" />
          </span>
          <div class="dc-id">
            <b>{{ d.deviceNo }}</b>
            <small>{{ typeMeta(d.type).label }}</small>
          </div>
          <button
            type="button"
            class="switch"
            :class="{ on: d.status === 1 }"
            role="switch"
            :aria-checked="d.status === 1"
            :aria-label="`切换 ${d.name} 在线状态`"
            @click.stop="toggle(d)"
          >
            <i></i>
          </button>
        </div>
        <h4>{{ d.name }}</h4>
        <p class="dc-farm"><Icon name="map-pin" :size="12" />{{ farmName(d.farmId) }}</p>
        <div class="dc-foot">
          <StatusTag :type="d.status === 1 ? 'online' : 'offline'" />
          <span class="dc-heart"><Icon name="clock" :size="12" />{{ d.lastHeartbeat ? fmtDate(d.lastHeartbeat) : '暂无心跳' }}</span>
        </div>
        <span class="dc-glow" aria-hidden="true"></span>
      </article>
      <div v-if="!filtered.length && !loading" class="empty-state span-all">
        <Icon name="device" :size="26" />
        <p>当前筛选下暂无设备</p>
      </div>
    </div>

    <DismissPanel
      v-model:open="drawerOpen"
      side="right"
      :title="selected ? `${selected.deviceNo} · ${selected.name}` : '设备详情'"
      eyebrow="AGRI-DEVICE · TELEMETRY"
      :subtitle="selected ? farmName(selected.farmId) : ''"
      width="420px"
    >
      <template v-if="selected">
        <div class="drawer-status-row">
          <StatusTag :type="selected.status === 1 ? 'online' : 'offline'" />
          <span class="tag gray"><i class="tag-dot"></i>{{ typeMeta(selected.type).label }}</span>
          <span class="tag gray">ID {{ selected.id }}</span>
        </div>
        <div class="device-hero">
          <span class="dh-ring" :class="{ on: selected.status === 1 }">
            <Icon :name="typeMeta(selected.type).icon" :size="30" anim="breathe" :active="selected.status === 1" />
          </span>
          <div>
            <b>{{ selected.name }}</b>
            <small>{{ selected.deviceNo }} · {{ selected.type }}</small>
          </div>
        </div>
        <div class="drawer-kv">
          <div><span>所属地块 / 农场</span><b>{{ farmName(selected.farmId) }}</b></div>
          <div><span>设备类型</span><b>{{ typeMeta(selected.type).label }}</b></div>
          <div><span>当前状态</span><b>{{ selected.status === 1 ? '在线运行' : '离线待机' }}</b></div>
          <div><span>最近心跳</span><b>{{ fmtDate(selected.lastHeartbeat) }}</b></div>
          <div><span>接入时间</span><b>{{ fmtDate(selected.createTime) }}</b></div>
          <div><span>设备标识</span><b>{{ selected.deviceNo }}</b></div>
        </div>
        <div class="drawer-actions vertical">
          <button type="button" class="btn primary" @click="sendHeartbeat(selected)">
            <Icon name="activity" :size="15" /> 发送心跳上报
          </button>
          <button type="button" class="btn ghost" @click="toggle(selected)">
            <Icon name="refresh" :size="14" /> {{ selected.status === 1 ? '置为离线' : '置为在线' }}
          </button>
        </div>
        <p class="drawer-tip"><Icon name="info" :size="13" /> 状态切换与心跳上报都会经网关直达 agri-device，并在灵动岛生成同源任务记录。</p>
      </template>
    </DismissPanel>
  </section>
</template>
