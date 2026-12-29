<script setup>
import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import PageHead from '../components/PageHead.vue';
import StatCard from '../components/StatCard.vue';
import DismissPanel from '../components/DismissPanel.vue';
import LiquidGlass from '../components/LiquidGlass.vue';
import SegmentedControl from '../components/SegmentedControl.vue';
import StatusTag from '../components/StatusTag.vue';
import VariableProgress from '../components/VariableProgress.vue';
import Icon from '../components/Icon.vue';
import * as api from '../api';
import { auth } from '../store/auth';
import { useToast } from '../composables/useToast';
import { trackTask } from '../composables/useTasks';
import { farmTypeText, fmtDate, fmtNum, toCsv, downloadText } from '../utils/format';

const route = useRoute();
const router = useRouter();
const { toast } = useToast();

const farms = ref([]);
const batchesByFarm = reactive({});
const historyBatches = ref([]);
const historyStatus = ref('');
const historyKeyword = ref('');
const farmLayoutRef = ref(null);
const stats = ref(null);
const loading = ref(true);

const keyword = ref('');
const farmTypeFilter = ref('');
const farmerFilter = ref('');
const batchStatusFilter = ref('');
const typeOptions = [
  { value: '', label: '全部' },
  { value: 1, label: '大田' },
  { value: 2, label: '大棚' },
  { value: 3, label: '果园' }
];
const batchStatusOptions = [
  { value: '', label: '全部批次' },
  { value: 1, label: '生长中' },
  { value: 2, label: '已收获' }
];
const farmerOptions = computed(() => {
  const ids = [...new Set(farms.value.map((f) => f.userId).filter((v) => v != null))].sort((a, b) => a - b);
  return [{ value: '', label: '全部农户' }, ...ids.map((id) => ({ value: id, label: `农户 #${id}` }))];
});

const selectedFarmId = ref(null);
const selectedFarm = computed(
  () => farms.value.find((f) => String(f.id) === String(selectedFarmId.value)) || null
);
const allBatches = computed(() => historyBatches.value);
const growingCount = computed(() => allBatches.value.filter((b) => b.status === 1).length);
const harvestedCount = computed(() => allBatches.value.filter((b) => b.status === 2).length);
const totalArea = computed(() => farms.value.reduce((s, f) => s + Number(f.area || 0), 0));
const cropCount = computed(() => new Set(farms.value.map((f) => f.cropType).filter(Boolean)).size);
const totalYield = computed(() => allBatches.value.reduce((s, b) => s + Number(b.expectYield || 0), 0));

function farmNameOf(farmId) {
  return farms.value.find((f) => String(f.id) === String(farmId))?.name || `地块 #${farmId}`;
}

function farmBatchStats(farmId) {
  const list = batchesByFarm[farmId] || [];
  return {
    total: list.length,
    growing: list.filter((b) => b.status === 1).length,
    harvested: list.filter((b) => b.status === 2).length
  };
}

function farmYield(farmId) {
  return (batchesByFarm[farmId] || []).reduce((s, b) => s + Number(b.expectYield || 0), 0);
}

/** 距收获天数提示：未定 / 超期 / 今日可收 / N 天后可收 */
function harvestHint(b) {
  if (b.status !== 1) return { text: b.harvestDate ? `收获于 ${b.harvestDate}` : '已完成收获', tone: 'done' };
  if (!b.harvestDate) return { text: '未定收获期', tone: 'muted' };
  const end = Date.parse(b.harvestDate);
  if (!Number.isFinite(end)) return { text: '未定收获期', tone: 'muted' };
  const days = Math.ceil((end - Date.now()) / 86400000);
  if (days < 0) return { text: `超期 ${-days} 天`, tone: 'warn' };
  if (days === 0) return { text: '今日可收', tone: 'warn' };
  return { text: `${days} 天后可收`, tone: 'ok' };
}

const historyRows = computed(() => {
  const kw = historyKeyword.value.trim().toLowerCase();
  return allBatches.value.filter((b) => {
    if (historyStatus.value !== '' && Number(b.status) !== Number(historyStatus.value)) return false;
    if (!kw) return true;
    return [b.cropName, b.variety, farmNameOf(b.farmId)]
      .filter(Boolean)
      .some((t) => String(t).toLowerCase().includes(kw));
  });
});

const filteredFarms = computed(() => {
  const kw = keyword.value.trim().toLowerCase();
  return farms.value.filter((f) => {
    if (farmTypeFilter.value !== '' && Number(f.farmType) !== Number(farmTypeFilter.value)) return false;
    if (farmerFilter.value !== '' && Number(f.userId) !== Number(farmerFilter.value)) return false;
    if (!kw) return true;
    return [f.name, f.cropType, f.address]
      .filter(Boolean)
      .some((t) => String(t).toLowerCase().includes(kw));
  });
});

const selectedBatches = computed(() => {
  const list = batchesByFarm[selectedFarmId.value] || [];
  if (batchStatusFilter.value === '') return list;
  return list.filter((b) => Number(b.status) === Number(batchStatusFilter.value));
});

const summaryRows = computed(() => (stats.value?.byFarm ? stats.value.byFarm : []));

/* ---------------- 数据加载 ---------------- */

async function loadBatchesAll() {
  try {
    const list = (await api.listBatchesAll()) || [];
    historyBatches.value = list;
    Object.keys(batchesByFarm).forEach((k) => delete batchesByFarm[k]);
    list.forEach((b) => {
      if (!batchesByFarm[b.farmId]) batchesByFarm[b.farmId] = [];
      batchesByFarm[b.farmId].push(b);
    });
  } catch (e) {
    toast('批次加载失败：' + e.message, 'error');
  }
}

async function loadStats() {
  try {
    stats.value = await api.farmStats();
  } catch (e) {
    stats.value = null;
  }
}

async function loadAll(showLoading = false) {
  if (showLoading) loading.value = true;
  try {
    farms.value = (await api.listFarms()) || [];
    await loadBatchesAll();
    await loadStats();
    const q = route.query.farmId;
    if (q && farms.value.some((f) => String(f.id) === String(q))) selectedFarmId.value = Number(q);
    else if (!selectedFarmId.value && farms.value.length) selectedFarmId.value = farms.value[0].id;
    if (selectedFarmId.value && !farms.value.some((f) => String(f.id) === String(selectedFarmId.value))) {
      selectedFarmId.value = farms.value[0]?.id ?? null;
    }
  } catch (e) {
    toast('农场基地加载失败：' + e.message, 'error');
  } finally {
    if (showLoading) loading.value = false;
  }
}

async function reloadRow() {
  await Promise.all([loadBatchesAll(), loadStats()]);
}

/* 右栏地块详情所需的设备在线数（按地块缓存） */
const devicesByFarm = reactive({});

async function loadSideDevices(farmId) {
  if (!farmId || devicesByFarm[farmId]) return;
  try {
    devicesByFarm[farmId] = (await api.listDevices(farmId)) || [];
  } catch (e) {
    devicesByFarm[farmId] = [];
  }
}

const sideDevices = computed(() => devicesByFarm[selectedFarmId.value] || []);
const sideOnline = computed(() => sideDevices.value.filter((d) => d.status === 1).length);
const sideStats = computed(() => farmBatchStats(selectedFarmId.value));

watch(
  () => selectedFarmId.value,
  (id) => {
    if (id) loadSideDevices(id);
  },
  { immediate: true }
);

function selectFarm(f) {
  closeEditors();
  selectedFarmId.value = f.id;
  router.replace({ query: { ...route.query, farmId: String(f.id) } }).catch(() => {});
}

function refresh() {
  trackTask(
    {
      title: '同步农场与批次',
      subtitle: 'agri-farm · 地块与种植批次',
      service: 'agri-farm',
      kind: 'sync',
      route: '/farm',
      completeMessage: '农场数据已同步'
    },
    async ({ update }) => {
      update(38);
      await loadAll(false);
      update(90);
    }
  )
    .then(() => toast('农场与批次数据已同步', 'success'))
    .catch((e) => toast('同步失败：' + e.message, 'error'));
}

function batchProgress(b) {
  if (b.status !== 1) return 100;
  const start = Date.parse(b.plantDate);
  const end = Date.parse(b.harvestDate);
  if (!Number.isFinite(start) || !Number.isFinite(end) || end <= start) return 48;
  const pct = ((Date.now() - start) / (end - start)) * 100;
  return Math.min(98, Math.max(6, pct));
}

/* ---------------- 地块档案表单 ---------------- */

const showFarmForm = ref(false);
const savingFarm = ref(false);
const editingFarmId = ref(null);
const farmForm = reactive({ name: '', area: '', address: '', cropType: '', farmType: 1 });

function openFarmCreate() {
  closeEditors();
  editingFarmId.value = null;
  Object.assign(farmForm, { name: '', area: '', address: '', cropType: '', farmType: 1 });
  showFarmForm.value = true;
}

function openFarmEdit(farm) {
  closeEditors();
  editingFarmId.value = farm.id;
  Object.assign(farmForm, {
    name: farm.name || '',
    area: farm.area ?? '',
    address: farm.address || '',
    cropType: farm.cropType || '',
    farmType: Number(farm.farmType) || 1
  });
  showFarmForm.value = true;
}

async function submitFarm() {
  if (savingFarm.value) return;
  if (!farmForm.name.trim()) return toast('请填写地块名称', 'warn');
  savingFarm.value = true;
  const isEdit = !!editingFarmId.value;
  try {
    const body = {
      userId: auth.user?.id || 1,
      name: farmForm.name.trim(),
      area: farmForm.area !== '' ? Number(farmForm.area) : null,
      address: farmForm.address.trim() || null,
      cropType: farmForm.cropType.trim() || null,
      farmType: Number(farmForm.farmType)
    };
    const saved = await trackTask(
      {
        title: `${isEdit ? '更新' : '新增'}地块 · ${body.name}`,
        subtitle: 'agri-farm · 地块档案',
        service: 'agri-farm',
        kind: 'sync',
        route: '/farm',
        steps: ['agri-farm · 校验地块档案', `agri-farm · ${isEdit ? '更新' : '写入'}地块`, '本地 · 刷新地块列表'],
        completeMessage: isEdit ? '地块档案已更新' : '地块已创建'
      },
      async ({ update }) => {
        update(40);
        const res = isEdit ? await api.updateFarm(editingFarmId.value, body) : await api.createFarm(body);
        update(78);
        await loadAll(false);
        update(94);
        return res;
      }
    );
    showFarmForm.value = false;
    toast(`地块「${saved.name}」已${isEdit ? '更新' : '创建'}`, 'success');
    if (!isEdit) selectFarm(saved);
  } catch (e) {
    toast('保存失败：' + e.message, 'error');
  } finally {
    savingFarm.value = false;
  }
}

/* ---------------- 批次表单 ---------------- */

const showBatchForm = ref(false);
const batchInline = ref(false);
const savingBatch = ref(false);
const editingBatchId = ref(null);
const batchFarmId = ref(null);
const batchForm = reactive({
  cropName: '',
  variety: '',
  plantDate: new Date().toISOString().slice(0, 10),
  harvestDate: '',
  expectYield: '',
  status: 1
});

function openBatchCreate() {
  if (batchInline.value) {
    batchInline.value = false;
    return;
  }
  const farm = selectedFarm.value || farms.value[0];
  if (!farm) return toast('请先创建或选择一块农场基地', 'warn');
  closeEditors();
  if (!selectedFarm.value) selectedFarmId.value = farm.id;
  editingBatchId.value = null;
  batchFarmId.value = farm.id;
  Object.assign(batchForm, {
    cropName: farm.cropType || '',
    variety: '',
    plantDate: new Date().toISOString().slice(0, 10),
    harvestDate: '',
    expectYield: '',
    status: 1
  });
  batchInline.value = true;
}

function openBatchEdit(b) {
  closeEditors();
  editingBatchId.value = b.id;
  batchFarmId.value = b.farmId;
  Object.assign(batchForm, {
    cropName: b.cropName || '',
    variety: b.variety || '',
    plantDate: b.plantDate || '',
    harvestDate: b.harvestDate || '',
    expectYield: b.expectYield ?? '',
    status: Number(b.status) || 1
  });
  showBatchForm.value = true;
}

async function submitBatch() {
  if (savingBatch.value || !batchFarmId.value) return;
  if (!batchForm.cropName.trim()) return toast('请填写作物名称', 'warn');
  savingBatch.value = true;
  const isEdit = !!editingBatchId.value;
  try {
    const body = {
      farmId: batchFarmId.value,
      cropName: batchForm.cropName.trim(),
      variety: batchForm.variety.trim() || null,
      plantDate: batchForm.plantDate || null,
      harvestDate: batchForm.harvestDate || null,
      expectYield: batchForm.expectYield !== '' ? Number(batchForm.expectYield) : null,
      status: Number(batchForm.status)
    };
    const saved = await trackTask(
      {
        title: `${isEdit ? '更新' : '新增'}种植批次 · ${body.cropName}`,
        subtitle: 'agri-farm · 种植批次',
        service: 'agri-farm',
        kind: 'sync',
        route: '/farm',
        query: { farmId: String(batchFarmId.value) },
        steps: ['agri-farm · 校验地块与作物', `agri-farm · ${isEdit ? '更新' : '写入'}批次`, '本地 · 刷新批次时间线'],
        completeMessage: isEdit ? '种植批次已更新' : '种植批次已创建'
      },
      async ({ update }) => {
        update(36);
        const res = isEdit
          ? await api.updateBatch(editingBatchId.value, body)
          : await api.createBatch(body);
        update(80);
        await reloadRow(batchFarmId.value);
        update(94);
        return res;
      }
    );
    showBatchForm.value = false;
    batchInline.value = false;
    toast(`批次「${saved.cropName}」已${isEdit ? '更新' : '创建'}`, 'success');
  } catch (e) {
    toast('保存失败：' + e.message, 'error');
  } finally {
    savingBatch.value = false;
  }
}

/* ---------------- 收获登记 ---------------- */

const showHarvest = ref(false);
const harvesting = ref(false);
const harvestTarget = ref(null);
const harvestForm = reactive({ harvestDate: new Date().toISOString().slice(0, 10), expectYield: '' });

function openHarvest(b) {
  closeEditors();
  harvestTarget.value = b;
  harvestForm.harvestDate = new Date().toISOString().slice(0, 10);
  harvestForm.expectYield = b.expectYield ?? '';
  showHarvest.value = true;
}

async function submitHarvest() {
  if (harvesting.value || !harvestTarget.value) return;
  harvesting.value = true;
  const target = harvestTarget.value;
  try {
    await trackTask(
      {
        title: `收获登记 · ${target.cropName}`,
        subtitle: `批次 #${target.id} · agri-farm`,
        service: 'agri-farm',
        kind: 'sync',
        route: '/farm',
        query: { farmId: String(target.farmId) },
        steps: ['agri-farm · 校验批次状态', 'agri-farm · 写入收获日期', '本地 · 刷新批次档案'],
        completeMessage: '收获登记已完成'
      },
      async ({ update }) => {
        update(40);
        await api.harvestBatch(target.id, {
          harvestDate: harvestForm.harvestDate || null,
          expectYield: harvestForm.expectYield !== '' ? Number(harvestForm.expectYield) : null
        });
        update(82);
        await reloadRow(target.farmId);
        update(94);
      }
    );
    showHarvest.value = false;
    toast(`批次「${target.cropName}」已标记为已收获`, 'success');
  } catch (e) {
    toast('收获登记失败：' + e.message, 'error');
  } finally {
    harvesting.value = false;
  }
}

/* ---------------- 上架商城 ---------------- */

const showPublish = ref(false);
const publishing = ref(false);
const publishTarget = ref(null);
const publishForm = reactive({ name: '', price: '', unit: '斤', stock: '', description: '' });

function openPublish(b) {
  closeEditors();
  publishTarget.value = b;
  Object.assign(publishForm, {
    name: `${b.cropName}${b.variety ? ' · ' + b.variety : ''}`,
    price: '',
    unit: '斤',
    stock: b.expectYield != null ? String(Math.round(Number(b.expectYield))) : '',
    description: `${selectedFarm.value?.name || ''} 直供 · 批次 #${b.id}`
  });
  showPublish.value = true;
}

async function submitPublish() {
  if (publishing.value || !publishTarget.value) return;
  if (!publishForm.name.trim()) return toast('请填写商品名称', 'warn');
  if (publishForm.price === '' || Number(publishForm.price) <= 0) return toast('请填写有效单价', 'warn');
  publishing.value = true;
  const target = publishTarget.value;
  try {
    const product = await trackTask(
      {
        title: `上架商城 · ${publishForm.name}`,
        subtitle: `批次 #${target.id} · agri-market`,
        service: 'agri-market',
        kind: 'sync',
        route: '/market',
        steps: ['agri-farm · 校验批次归属', 'agri-market · 写入商品档案', '本地 · 同步商城列表'],
        completeMessage: '农品已上架商城'
      },
      async ({ update }) => {
        update(38);
        const res = await api.createProduct({
          farmId: target.farmId,
          batchId: target.id,
          name: publishForm.name.trim(),
          price: Number(publishForm.price),
          unit: publishForm.unit,
          stock: publishForm.stock !== '' ? Number(publishForm.stock) : 0,
          description: publishForm.description.trim() || null,
          status: 1
        });
        update(90);
        return res;
      }
    );
    showPublish.value = false;
    toast(`商品「${product.name}」已上架农品商城`, 'success');
  } catch (e) {
    toast('上架失败：' + e.message, 'error');
  } finally {
    publishing.value = false;
  }
}

/* ---------------- 删除确认 ---------------- */

const confirmState = reactive({ open: false, kind: '', id: null, title: '', text: '', busy: false });

/** 单例控制：同一时间只允许一个内联编辑区展开，打开新的会收起旧的 */
function closeEditors() {
  showFarmForm.value = false;
  showBatchForm.value = false;
  batchInline.value = false;
  showHarvest.value = false;
  showPublish.value = false;
  confirmState.open = false;
}

function askDeleteFarm(farm) {
  closeEditors();
  Object.assign(confirmState, {
    open: true,
    kind: 'farm',
    id: farm.id,
    title: `删除地块「${farm.name}」`,
    text: `删除后该地块档案不可恢复；若地块下仍有种植批次，系统会拒绝删除。`
  });
}

function askDeleteBatch(b) {
  closeEditors();
  Object.assign(confirmState, {
    open: true,
    kind: 'batch',
    id: b.id,
    title: `删除批次「${b.cropName}」`,
    text: `批次 #${b.id} 的播种、预计产量等档案将被一并移除。`
  });
}

/** 当前展开内联编辑区的批次 id（用于卡片高亮） */
const batchEditorId = computed(() => {
  if (showBatchForm.value && editingBatchId.value) return editingBatchId.value;
  if (showHarvest.value && harvestTarget.value) return harvestTarget.value.id;
  if (showPublish.value && publishTarget.value) return publishTarget.value.id;
  if (confirmState.open && confirmState.kind === 'batch') return confirmState.id;
  return null;
});

/** 右栏是否有编辑区展开（展开时收起档案格与统计标签，给编辑区让出高度） */
const rightEditing = computed(
  () =>
    showFarmForm.value ||
    batchInline.value ||
    showBatchForm.value ||
    showHarvest.value ||
    showPublish.value ||
    confirmState.open
);

/* 编辑区展开后滚动到可视区，避免在固定高度卡片内被遮挡 */
watch(rightEditing, async (open) => {
  if (!open) return;
  await nextTick();
  document.querySelector('.inline-editor')?.scrollIntoView({ block: 'nearest' });
});

async function doDelete() {
  if (confirmState.busy) return;
  confirmState.busy = true;
  const { kind, id } = confirmState;
  try {
    if (kind === 'farm') {
      const farmId = id;
      await api.deleteFarm(farmId);
      delete batchesByFarm[farmId];
      if (String(selectedFarmId.value) === String(farmId)) selectedFarmId.value = null;
      await loadAll(false);
      toast('地块已删除', 'success');
    } else {
      const farmId = farms.value.find((f) => (batchesByFarm[f.id] || []).some((b) => b.id === id))?.id
        || selectedFarmId.value;
      await api.deleteBatch(id);
      if (farmId) await reloadRow(farmId);
      toast('批次已删除', 'success');
    }
    confirmState.open = false;
  } catch (e) {
    toast('删除失败：' + e.message, 'error');
  } finally {
    confirmState.busy = false;
  }
}

/* ---------------- 地块详情抽屉 ---------------- */

const detailOpen = ref(false);
const detail = ref(null);
const detailLoading = ref(false);
const detailDevices = ref([]);
const detailLatest = ref([]);
const detailRules = ref([]);
const detailAlerts = ref([]);

async function openDetail(farm) {
  detail.value = farm;
  detailOpen.value = true;
  detailLoading.value = true;
  detailDevices.value = [];
  detailLatest.value = [];
  detailRules.value = [];
  detailAlerts.value = [];
  try {
    const [devices, latest, rules, alerts] = await Promise.all([
      api.listDevices(farm.id).catch(() => []),
      api.latestData(farm.id).catch(() => []),
      api.listRules({ farmId: farm.id }).catch(() => []),
      api.listRecords({ farmId: farm.id }).catch(() => [])
    ]);
    detailDevices.value = devices || [];
    detailLatest.value = latest || [];
    detailRules.value = rules || [];
    detailAlerts.value = alerts || [];
  } finally {
    detailLoading.value = false;
  }
}

const detailBatchCount = computed(() =>
  detail.value ? (batchesByFarm[detail.value.id] || []).length : 0
);
const detailGrowing = computed(() =>
  detail.value ? (batchesByFarm[detail.value.id] || []).filter((b) => b.status === 1).length : 0
);
const detailOnline = computed(() => detailDevices.value.filter((d) => d.status === 1).length);
const detailPendingAlerts = computed(() => detailAlerts.value.filter((a) => a.status === 0).length);

function goto(path, query) {
  detailOpen.value = false;
  router.push({ path, query }).catch(() => {});
}

/* ---------------- 导出 ---------------- */

function exportCsv() {
  const rows = [['地块', '类型', '面积(亩)', '主栽作物', '地址', '批次数', '生长中', '预计产量(kg)']];
  filteredFarms.value.forEach((f) => {
    const list = batchesByFarm[f.id] || [];
    const growing = list.filter((b) => b.status === 1).length;
    const yieldSum = list.reduce((s, b) => s + Number(b.expectYield || 0), 0);
    rows.push([
      f.name,
      farmTypeText[f.farmType] || '其他',
      f.area ?? '',
      f.cropType || '',
      f.address || '',
      list.length,
      growing,
      Math.round(yieldSum)
    ]);
  });
  downloadText(`农场基地_${new Date().toISOString().slice(0, 10)}.csv`, toCsv(rows));
  toast('农场基地清单已导出', 'success');
}

function exportBatchesCsv() {
  const rows = [['批次', '作物', '品种', '归属地块', '播种日期', '收获日期', '预计产量(kg)', '状态']];
  historyRows.value.forEach((b) => {
    rows.push([
      b.id,
      b.cropName,
      b.variety || '',
      farmNameOf(b.farmId),
      b.plantDate || '',
      b.harvestDate || '',
      b.expectYield ?? '',
      b.status === 1 ? '生长中' : '已收获'
    ]);
  });
  downloadText(`种植批次_${new Date().toISOString().slice(0, 10)}.csv`, toCsv(rows));
  toast('批次历史已导出', 'success');
}

function focusFarm(row) {
  const farm = farms.value.find((f) => String(f.id) === String(row.farmId));
  if (!farm) return;
  selectFarm(farm);
  farmLayoutRef.value?.scrollIntoView({ behavior: 'smooth', block: 'start' });
}

watch(
  () => route.query.farmId,
  (val) => {
    if (val && String(val) !== String(selectedFarmId.value) && farms.value.some((f) => String(f.id) === String(val))) {
      selectedFarmId.value = Number(val);
    }
  }
);

onMounted(() => loadAll(true));
</script>

<template>
  <section class="view farm-view">
    <PageHead
      eyebrow="FARM & PLANTING BATCHES · PRODUCTION BASE"
      title="农场地块与种植批次"
      desc="agri-farm 维护农场地块与种植批次档案；与 agri-resource 的资源台账互为补充，为环境监测、适宜性评估与农品商城提供生产本底。"
      service="agri-farm"
      icon="farm"
    >
      <template #meta>
        <span class="meta-chip"><i class="live-dot"></i>{{ farms.length }} 个农场 / 基地</span>
        <span class="meta-chip"><Icon name="leaf" :size="13" />{{ growingCount }} 个批次生长中</span>
        <span class="meta-chip"><Icon name="layers" :size="13" />总面积 {{ fmtNum(totalArea, 1) }} 亩</span>
      </template>
      <template #actions>
        <button type="button" class="btn ghost" @click="exportCsv"><Icon name="download" :size="15" />导出清单</button>
        <button type="button" class="btn ghost" @click="refresh"><Icon name="refresh" :size="15" />同步数据</button>
        <button type="button" class="btn ghost" @click="openFarmCreate"><Icon name="layers" :size="15" />新增地块</button>
        <button type="button" class="btn primary" @click="openBatchCreate"><Icon name="plus" :size="15" />新增批次</button>
      </template>
    </PageHead>

    <div class="cards cards-4">
      <StatCard label="农场基地" icon="farm" :value="farms.length" unit="个" :sub="`覆盖 ${cropCount} 类主栽作物`" :delay="0" />
      <StatCard
        label="基地总面积"
        icon="layers"
        tone="blue"
        :value="fmtNum(totalArea, 1)"
        unit="亩"
        :sub="`平均 ${farms.length ? fmtNum(totalArea / farms.length, 1) : '0.0'} 亩 / 基地`"
        :delay="50"
      />
      <StatCard
        label="在长批次"
        icon="leaf"
        tone="amber"
        :value="growingCount"
        unit="批"
        :progress="allBatches.length ? Math.round((growingCount / allBatches.length) * 100) : 0"
        stage="running"
        :sub="`共 ${allBatches.length} 批 · 已收获 ${harvestedCount} 批`"
        :delay="100"
      />
      <StatCard
        label="预计总产量"
        icon="target"
        tone="rose"
        :value="fmtNum(totalYield, 0)"
        unit="kg"
        :sub="selectedFarm ? `当前基地：${selectedFarm.name}` : '覆盖全部地块批次'"
        :delay="150"
      />
    </div>

    <div ref="farmLayoutRef" class="farm-workbench">
      <div class="fw-main">
        <LiquidGlass variant="panel" :radius="16" :deform="0.5" class="filter-bar farm-filter">
          <div class="filter-inner">
            <label class="search-box">
              <Icon name="search" :size="15" />
              <input v-model="keyword" type="search" placeholder="搜索地块名称 / 主栽作物 / 地址" />
              <button v-if="keyword" type="button" class="search-clear" aria-label="清空搜索" @click="keyword = ''">
                <Icon name="close" :size="12" />
              </button>
            </label>
            <SegmentedControl v-model="farmTypeFilter" :options="typeOptions" size="sm" aria-label="地块类型筛选" />
            <label class="inline-select">
              <span><Icon name="user" :size="14" /> 所属农户</span>
              <select v-model="farmerFilter">
                <option v-for="o in farmerOptions" :key="String(o.value)" :value="o.value">{{ o.label }}</option>
              </select>
            </label>
            <label class="inline-select">
              <span><Icon name="filter" :size="14" /> 批次状态</span>
              <select v-model="batchStatusFilter">
                <option v-for="o in batchStatusOptions" :key="String(o.value)" :value="o.value">{{ o.label }}</option>
              </select>
            </label>
            <span class="filter-count">{{ filteredFarms.length }} / {{ farms.length }} 个地块</span>
          </div>
        </LiquidGlass>
        <div class="farm-grid" :class="{ 'is-loading': loading }">
          <article
            v-for="(f, i) in filteredFarms"
            :key="f.id"
            class="farm-card"
            :class="{ active: String(f.id) === String(selectedFarmId) }"
            v-spring-reveal="{ delay: i * 45, y: 14, scale: 0.99 }"
            v-spring-hover="{ y: -2, scale: 1.008 }"
            tabindex="0"
            role="button"
            @click="selectFarm(f)"
            @keydown.enter="selectFarm(f)"
          >
            <div class="fc-head">
              <span class="fc-type"><i class="pill-dot" :class="{ growing: farmBatchStats(f.id).growing }"></i>{{ farmTypeText[f.farmType] || '其他' }}</span>
              <span v-if="String(f.id) === String(selectedFarmId)" class="fc-current">当前查看</span>
              <div class="fc-tools">
                <button type="button" class="fc-tool" title="地块详情" aria-label="地块详情" @click.stop="openDetail(f)">
                  <Icon name="eye" :size="12" />
                </button>
                <button type="button" class="fc-tool" title="编辑地块" aria-label="编辑地块" @click.stop="openFarmEdit(f)">
                  <Icon name="settings" :size="12" />
                </button>
                <button type="button" class="fc-tool danger" title="删除地块" aria-label="删除地块" @click.stop="askDeleteFarm(f)">
                  <Icon name="close" :size="12" />
                </button>
              </div>
            </div>
            <h4>{{ f.name }}</h4>
            <p class="fc-addr"><Icon name="map-pin" :size="12" />{{ f.address || '暂无地址信息' }}</p>
            <div class="fc-stats">
              <span><b>{{ fmtNum(f.area, 1) }}</b><em>面积 · 亩</em></span>
              <span><b>{{ farmBatchStats(f.id).total }}</b><em>种植批次</em></span>
              <span><b>{{ fmtNum(farmYield(f.id), 0) }}</b><em>预计产量 kg</em></span>
            </div>
            <div class="fc-status">
              <span class="fc-pill"><i class="pill-dot growing"></i>生长中 {{ farmBatchStats(f.id).growing }}</span>
              <span class="fc-pill"><i class="pill-dot"></i>已收获 {{ farmBatchStats(f.id).harvested }}</span>
              <span class="fc-enter"><Icon name="arrow-right" :size="12" /></span>
            </div>
          </article>
          <div v-if="!filteredFarms.length && !loading" class="empty-state span-all">
            <Icon name="search" :size="24" />
            <p>{{ farms.length ? '当前筛选条件下暂无地块，试试调整类型或关键词' : '暂无农场基地数据' }}</p>
          </div>
        </div>
      </div>

      <aside class="fw-side" :class="{ 'is-editing': rightEditing }">
        <LiquidGlass v-if="selectedFarm" variant="panel" :radius="16" :deform="0.4" class="farm-detail" :class="{ 'is-editing': rightEditing }">
          <div class="fd-head">
            <span class="snap-eyebrow">FARM #{{ selectedFarm.id }} · {{ farmTypeText[selectedFarm.farmType] || '其他' }}</span>
            <h3>{{ selectedFarm.name }}</h3>
            <p class="fd-addr"><Icon name="map-pin" :size="12" />{{ selectedFarm.address || '暂无地址信息' }}</p>
          </div>
          <div class="fd-kv">
            <div><span>面积</span><b>{{ fmtNum(selectedFarm.area, 1) }} 亩</b></div>
            <div><span>主栽作物</span><b>{{ selectedFarm.cropType || '—' }}</b></div>
            <div><span>批次 / 生长中</span><b>{{ sideStats.total }} / {{ sideStats.growing }}</b></div>
            <div>
              <span>接入设备</span>
              <b>{{ devicesByFarm[selectedFarm.id] ? `${sideOnline} / ${sideDevices.length} 在线` : '读取中…' }}</b>
            </div>
          </div>
          <div class="fd-actions">
            <button type="button" class="btn ghost" @click="openFarmEdit(selectedFarm)"><Icon name="settings" :size="14" />编辑地块</button>
            <button type="button" class="btn ghost" @click="openDetail(selectedFarm)"><Icon name="eye" :size="14" />地块画像</button>
            <button
              type="button"
              class="btn primary"
              :class="{ 'is-open': batchInline }"
              :aria-expanded="batchInline"
              aria-controls="batch-inline-editor"
              @click="openBatchCreate"
            >
              <Icon :name="batchInline ? 'minus' : 'plus'" :size="14" />{{ batchInline ? '收起新增批次' : '新增批次' }}
            </button>
          </div>

          <!-- 地块档案：卡片内联编辑区 -->
          <form v-if="showFarmForm" class="inline-editor" @submit.prevent="submitFarm">
            <div class="ie-head">
              <b>{{ editingFarmId ? '编辑地块档案' : '新增农场地块' }}</b>
              <button type="button" class="ie-x" aria-label="收起地块编辑区" @click="showFarmForm = false">
                <Icon name="close" :size="12" />
              </button>
            </div>
            <div class="ie-body">
              <div class="ie-grid">
                <label class="field span-2">
                  <span>地块 / 大棚名称 *</span>
                  <input v-model="farmForm.name" type="text" maxlength="40" placeholder="如：3号智能温室" />
                </label>
                <label class="field">
                  <span>地块类型</span>
                  <select v-model="farmForm.farmType">
                    <option :value="1">大田</option>
                    <option :value="2">大棚</option>
                    <option :value="3">果园</option>
                  </select>
                </label>
                <label class="field">
                  <span>面积（亩）</span>
                  <input v-model="farmForm.area" type="number" min="0" step="0.1" placeholder="12.5" />
                </label>
                <label class="field">
                  <span>主栽作物</span>
                  <input v-model="farmForm.cropType" type="text" maxlength="30" placeholder="番茄 / 苹果" />
                </label>
                <label class="field">
                  <span>地址</span>
                  <input v-model="farmForm.address" type="text" maxlength="80" placeholder="青岛市黄岛区" />
                </label>
              </div>
            </div>
            <div class="ie-foot">
              <span class="ie-hint">保存后写入 agri-farm 地块档案</span>
              <button type="button" class="mini-btn ghost" @click="showFarmForm = false">取消</button>
              <button type="submit" class="mini-btn primary" :disabled="savingFarm">{{ savingFarm ? '保存中…' : '保存地块' }}</button>
            </div>
          </form>

          <!-- 地块删除：卡片内联确认 -->
          <div v-if="confirmState.open && confirmState.kind === 'farm'" class="inline-editor danger">
            <div class="ie-head">
              <b>{{ confirmState.title }}</b>
              <button type="button" class="ie-x" aria-label="取消删除" @click="confirmState.open = false">
                <Icon name="close" :size="12" />
              </button>
            </div>
            <div class="ie-body">
              <p class="ie-text">{{ confirmState.text }}</p>
            </div>
            <div class="ie-foot">
              <button type="button" class="mini-btn ghost" @click="confirmState.open = false">取消</button>
              <button type="button" class="mini-btn danger" :disabled="confirmState.busy" @click="doDelete">
                {{ confirmState.busy ? '删除中…' : '确认删除' }}
              </button>
            </div>
          </div>

          <div class="fd-sep"></div>
          <div class="fd-sub">
            <span>种植批次</span>
            <div class="fd-sub-tags">
              <span class="bp-chip"><i class="pill-dot growing"></i>生长中 {{ sideStats.growing }}</span>
              <span class="bp-chip"><i class="pill-dot"></i>已收获 {{ sideStats.harvested }}</span>
            </div>
          </div>
          <div class="batch-list">
            <!-- 新增批次：仅在本卡片内展开的内联编辑区 -->
            <form v-if="batchInline" id="batch-inline-editor" class="inline-editor" @submit.prevent="submitBatch">
              <div class="ie-head">
                <span class="ie-ico"><Icon name="layers" :size="14" /></span>
                <div class="ie-title">
                  <b>新增种植批次</b>
                  <small>归属地块：{{ selectedFarm?.name }} · 写入 agri-farm 批次档案</small>
                </div>
                <button type="button" class="ie-x" aria-label="收起新增批次编辑区" @click="batchInline = false">
                  <Icon name="close" :size="12" />
                </button>
              </div>
              <div class="ie-body">
                <div class="ie-grid">
                  <label class="field">
                    <span>作物名称 *</span>
                    <input v-model="batchForm.cropName" type="text" maxlength="30" placeholder="番茄 / 黄瓜" />
                  </label>
                  <label class="field">
                    <span>品种</span>
                    <input v-model="batchForm.variety" type="text" maxlength="30" placeholder="普罗旺斯" />
                  </label>
                  <label class="field">
                    <span>播种日期</span>
                    <input v-model="batchForm.plantDate" type="date" />
                  </label>
                  <label class="field">
                    <span>预计收获</span>
                    <input v-model="batchForm.harvestDate" type="date" />
                  </label>
                  <label class="field">
                    <span>预计产量 kg</span>
                    <input v-model="batchForm.expectYield" type="number" min="0" step="10" placeholder="6000" />
                  </label>
                  <label class="field">
                    <span>批次状态</span>
                    <select v-model="batchForm.status">
                      <option :value="1">生长中</option>
                      <option :value="2">已收获</option>
                    </select>
                  </label>
                </div>
              </div>
              <div class="ie-foot">
                <span class="ie-hint"><Icon name="info" :size="11" /> 预计产量可留空，后续收获登记时补录</span>
                <button type="button" class="mini-btn ghost" @click="batchInline = false">取消</button>
                <button type="submit" class="mini-btn primary" :disabled="savingBatch">{{ savingBatch ? '保存中…' : '保存批次' }}</button>
              </div>
            </form>

            <article
              v-for="(b, i) in selectedBatches"
              :key="b.id"
              class="batch-card"
              :class="{ done: b.status !== 1, editing: batchEditorId === b.id }"
              v-spring-reveal="{ delay: i * 55, y: 14, scale: 0.985 }"
            >
              <!-- 编辑批次 -->
              <form v-if="showBatchForm && editingBatchId === b.id" class="inline-editor in-card" @submit.prevent="submitBatch">
                <div class="ie-head">
                  <b>编辑批次 #{{ b.id }}</b>
                  <button type="button" class="ie-x" aria-label="收起批次编辑区" @click="showBatchForm = false">
                    <Icon name="close" :size="12" />
                  </button>
                </div>
                <div class="ie-body">
                  <div class="ie-grid">
                    <label class="field">
                      <span>作物名称 *</span>
                      <input v-model="batchForm.cropName" type="text" maxlength="30" />
                    </label>
                    <label class="field">
                      <span>品种</span>
                      <input v-model="batchForm.variety" type="text" maxlength="30" />
                    </label>
                    <label class="field">
                      <span>播种日期</span>
                      <input v-model="batchForm.plantDate" type="date" />
                    </label>
                    <label class="field">
                      <span>预计收获</span>
                      <input v-model="batchForm.harvestDate" type="date" />
                    </label>
                    <label class="field">
                      <span>预计产量 kg</span>
                      <input v-model="batchForm.expectYield" type="number" min="0" step="10" />
                    </label>
                    <label class="field">
                      <span>批次状态</span>
                      <select v-model="batchForm.status">
                        <option :value="1">生长中</option>
                        <option :value="2">已收获</option>
                      </select>
                    </label>
                  </div>
                </div>
                <div class="ie-foot">
                  <button type="button" class="mini-btn ghost" @click="showBatchForm = false">取消</button>
                  <button type="submit" class="mini-btn primary" :disabled="savingBatch">{{ savingBatch ? '保存中…' : '保存修改' }}</button>
                </div>
              </form>

              <!-- 收获登记 -->
              <form v-else-if="showHarvest && harvestTarget && harvestTarget.id === b.id" class="inline-editor in-card" @submit.prevent="submitHarvest">
                <div class="ie-head">
                  <b>收获登记 · {{ b.cropName }}</b>
                  <button type="button" class="ie-x" aria-label="收起收获登记" @click="showHarvest = false">
                    <Icon name="close" :size="12" />
                  </button>
                </div>
                <div class="ie-body">
                  <div class="ie-grid">
                    <label class="field">
                      <span>实际收获日期</span>
                      <input v-model="harvestForm.harvestDate" type="date" />
                    </label>
                    <label class="field">
                      <span>实际产量 kg</span>
                      <input v-model="harvestForm.expectYield" type="number" min="0" step="10" placeholder="留空保留预计产量" />
                    </label>
                  </div>
                </div>
                <div class="ie-foot">
                  <span class="ie-hint">登记后批次状态置为「已收获」</span>
                  <button type="button" class="mini-btn ghost" @click="showHarvest = false">取消</button>
                  <button type="submit" class="mini-btn primary" :disabled="harvesting">{{ harvesting ? '登记中…' : '确认收获' }}</button>
                </div>
              </form>

              <!-- 上架商城 -->
              <form v-else-if="showPublish && publishTarget && publishTarget.id === b.id" class="inline-editor in-card" @submit.prevent="submitPublish">
                <div class="ie-head">
                  <b>上架商城 · 批次 #{{ b.id }}</b>
                  <button type="button" class="ie-x" aria-label="收起上架表单" @click="showPublish = false">
                    <Icon name="close" :size="12" />
                  </button>
                </div>
                <div class="ie-body">
                  <div class="ie-grid">
                    <label class="field span-2">
                      <span>商品名称 *</span>
                      <input v-model="publishForm.name" type="text" maxlength="60" />
                    </label>
                    <label class="field">
                      <span>单价（元）*</span>
                      <input v-model="publishForm.price" type="number" min="0" step="0.1" placeholder="6.5" />
                    </label>
                    <label class="field">
                      <span>计价单位</span>
                      <select v-model="publishForm.unit">
                        <option value="斤">斤</option>
                        <option value="kg">kg</option>
                        <option value="箱">箱</option>
                      </select>
                    </label>
                    <label class="field">
                      <span>上架库存</span>
                      <input v-model="publishForm.stock" type="number" min="0" step="1" placeholder="0" />
                    </label>
                    <label class="field">
                      <span>批次产量（kg）</span>
                      <input :value="b.expectYield != null ? fmtNum(b.expectYield, 0) : '—'" type="text" disabled />
                    </label>
                    <label class="field span-2">
                      <span>商品描述</span>
                      <input v-model="publishForm.description" type="text" maxlength="120" />
                    </label>
                  </div>
                </div>
                <div class="ie-foot">
                  <button type="button" class="mini-btn ghost" @click="showPublish = false">取消</button>
                  <button type="submit" class="mini-btn primary" :disabled="publishing">{{ publishing ? '上架中…' : '上架商城' }}</button>
                </div>
              </form>

              <!-- 删除确认 -->
              <div v-else-if="confirmState.open && confirmState.kind === 'batch' && confirmState.id === b.id" class="inline-editor danger in-card">
                <div class="ie-head">
                  <b>{{ confirmState.title }}</b>
                  <button type="button" class="ie-x" aria-label="取消删除" @click="confirmState.open = false">
                    <Icon name="close" :size="12" />
                  </button>
                </div>
                <div class="ie-body">
                  <p class="ie-text">{{ confirmState.text }}</p>
                </div>
                <div class="ie-foot">
                  <button type="button" class="mini-btn ghost" @click="confirmState.open = false">取消</button>
                  <button type="button" class="mini-btn danger" :disabled="confirmState.busy" @click="doDelete">
                    {{ confirmState.busy ? '删除中…' : '确认删除' }}
                  </button>
                </div>
              </div>

              <template v-else>
                <div class="bc-head">
                  <div class="bc-title">
                    <span class="bc-ico"><Icon name="leaf" :size="15" /></span>
                    <div>
                      <b>{{ b.cropName }}</b>
                      <small>{{ b.variety || '未登记品种' }} · 批次 #{{ b.id }}</small>
                    </div>
                  </div>
                  <div class="bc-tags">
                    <span class="tag" :class="b.status === 1 ? '' : 'gray'"><i class="tag-dot"></i>{{ b.status === 1 ? '生长中' : '已收获' }}</span>
                    <span class="bc-days" :class="harvestHint(b).tone">{{ harvestHint(b).text }}</span>
                  </div>
                </div>
                <div class="bc-dates">
                  <span><em>播种</em><b>{{ b.plantDate || '—' }}</b></span>
                  <span class="bc-line"><i :style="{ width: `${batchProgress(b)}%` }"></i></span>
                  <span><em>预计收获</em><b>{{ b.harvestDate || '—' }}</b></span>
                </div>
                <VariableProgress :value="batchProgress(b)" :stage="b.status === 1 ? 'running' : 'complete'" :segments="18" :height="6" />
                <div class="bc-foot">
                  <span>预计产量 <b>{{ b.expectYield != null ? fmtNum(b.expectYield, 0) : '—' }} kg</b></span>
                  <span>建档 {{ fmtDate(b.createTime, 'date') }}</span>
                </div>
                <div class="bc-actions">
                  <button type="button" class="mini-btn ghost" @click="openBatchEdit(b)"><Icon name="settings" :size="11" />编辑</button>
                  <button v-if="b.status === 1" type="button" class="mini-btn ghost" @click="openHarvest(b)"><Icon name="check" :size="11" />收获登记</button>
                  <button type="button" class="mini-btn ghost" @click="openPublish(b)"><Icon name="market" :size="11" />上架商城</button>
                  <button type="button" class="mini-btn ghost danger" @click="askDeleteBatch(b)"><Icon name="close" :size="11" />删除</button>
                </div>
              </template>
            </article>
            <div v-if="!selectedBatches.length && !batchInline" class="empty-state">
              <Icon name="leaf" :size="24" />
              <p>{{ (batchesByFarm[selectedFarm.id] || []).length ? '当前批次状态筛选下暂无记录' : '该基地暂无种植批次，点击上方「新增批次」创建。' }}</p>
            </div>
          </div>
        </LiquidGlass>
        <div v-else class="empty-state"><p>请选择一个农场基地</p></div>
      </aside>
    </div>

    <LiquidGlass variant="panel" :radius="18" :deform="0.4" class="farm-summary">
      <div class="fs-head">
        <span class="snap-eyebrow">YIELD CALIBER · BY FARM</span>
        <h3><Icon name="stack" :size="15" /> 按地块汇总作物面积与预计产量</h3>
      </div>
      <div class="fs-scroll">
        <table class="fs-table">
          <thead>
            <tr>
              <th>地块</th>
              <th>类型</th>
              <th>面积（亩）</th>
              <th>批次 / 生长中</th>
              <th>预计产量（kg）</th>
              <th>作物构成</th>
            </tr>
          </thead>
          <tbody>
            <tr
              v-for="row in summaryRows"
              :key="row.farmId"
              class="fs-row"
              :class="{ active: String(row.farmId) === String(selectedFarmId) }"
              tabindex="0"
              @click="focusFarm(row)"
              @keydown.enter="focusFarm(row)"
            >
              <td><b>{{ row.farmName }}</b><Icon class="fs-go" name="arrow-right" :size="11" /></td>
              <td>{{ farmTypeText[row.farmType] || '其他' }}</td>
              <td class="num">{{ fmtNum(row.area, 1) }}</td>
              <td class="num">{{ row.batchCount }} / {{ row.growingCount }}</td>
              <td class="num">{{ fmtNum(row.expectYield, 0) }}</td>
              <td>
                <span v-for="c in row.crops" :key="c.cropName" class="fs-crop">
                  {{ c.cropName }}<em>{{ c.batchCount }} 批 · {{ fmtNum(c.expectYield, 0) }}kg</em>
                </span>
                <span v-if="!row.crops.length" class="fs-crop muted">暂无批次</span>
              </td>
            </tr>
            <tr v-if="!summaryRows.length">
              <td colspan="6" class="fs-empty">暂无统计数据</td>
            </tr>
          </tbody>
        </table>
      </div>
    </LiquidGlass>

    <LiquidGlass variant="panel" :radius="18" :deform="0.4" class="farm-summary">
      <div class="fs-head">
        <span class="snap-eyebrow">BATCH HISTORY · ALL FARMS</span>
        <h3><Icon name="history" :size="15" /> 批次历史与收获跟踪</h3>
      </div>
      <div class="bh-tools">
        <SegmentedControl v-model="historyStatus" :options="batchStatusOptions" size="sm" aria-label="批次历史状态筛选" />
        <label class="search-box bh-search">
          <Icon name="search" :size="14" />
          <input v-model="historyKeyword" type="search" placeholder="搜索作物 / 品种 / 地块" />
          <button v-if="historyKeyword" type="button" class="search-clear" aria-label="清空批次搜索" @click="historyKeyword = ''">
            <Icon name="close" :size="11" />
          </button>
        </label>
        <span class="filter-count">共 {{ historyRows.length }} 个批次 · 生长中 {{ growingCount }} · 已收获 {{ harvestedCount }}</span>
        <button type="button" class="mini-btn ghost" @click="exportBatchesCsv"><Icon name="download" :size="11" />导出批次</button>
      </div>
      <div class="fs-scroll">
        <table class="fs-table">
          <thead>
            <tr>
              <th>批次</th>
              <th>作物 / 品种</th>
              <th>归属地块</th>
              <th>播种 → 收获</th>
              <th>预计产量（kg）</th>
              <th>状态</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="b in historyRows" :key="b.id">
              <td class="num">#{{ b.id }}</td>
              <td><b>{{ b.cropName }}</b><em class="bh-variety">{{ b.variety || '未登记品种' }}</em></td>
              <td>{{ farmNameOf(b.farmId) }}</td>
              <td class="num">{{ b.plantDate || '—' }} → {{ b.status === 2 ? b.harvestDate || '—' : b.harvestDate || '待定' }}</td>
              <td class="num">{{ b.expectYield != null ? fmtNum(b.expectYield, 0) : '—' }}</td>
              <td>
                <span class="tag" :class="b.status === 1 ? '' : 'gray'"><i class="tag-dot"></i>{{ b.status === 1 ? '生长中' : '已收获' }}</span>
              </td>
              <td>
                <div class="bh-actions">
                  <button type="button" class="mini-btn ghost" @click="openBatchEdit(b)"><Icon name="settings" :size="11" />编辑</button>
                  <button v-if="b.status === 1" type="button" class="mini-btn ghost" @click="openHarvest(b)"><Icon name="check" :size="11" />收获</button>
                  <button type="button" class="mini-btn ghost" @click="openPublish(b)"><Icon name="market" :size="11" />上架</button>
                  <button type="button" class="mini-btn ghost danger" @click="askDeleteBatch(b)"><Icon name="close" :size="11" />删除</button>
                </div>
              </td>
            </tr>
            <tr v-if="!historyRows.length">
              <td colspan="7" class="fs-empty">当前筛选下暂无批次记录</td>
            </tr>
          </tbody>
        </table>
      </div>
    </LiquidGlass>

    <!-- 地块详情抽屉 -->
    <DismissPanel
      v-model:open="detailOpen"
      side="right"
      :title="detail ? `${detail.name} · 地块画像` : '地块详情'"
      eyebrow="AGRI-FARM · FARM PROFILE"
      :subtitle="detail ? `${detail.cropType || '—'} · ${fmtNum(detail.area, 1)} 亩 · ${farmTypeText[detail.farmType] || '其他'}` : ''"
      width="460px"
    >
      <template v-if="detail">
        <div class="drawer-status-row">
          <span class="tag"><i class="tag-dot"></i>{{ farmTypeText[detail.farmType] || '其他' }}</span>
          <span class="tag gray">FARM #{{ detail.id }}</span>
          <span class="tag gray">{{ detailBatchCount }} 批 · 生长中 {{ detailGrowing }}</span>
          <span v-if="detailPendingAlerts" class="tag danger">{{ detailPendingAlerts }} 条待处理告警</span>
        </div>

        <div class="drawer-kv">
          <div><span>地块名称</span><b>{{ detail.name }}</b></div>
          <div><span>地块类型</span><b>{{ farmTypeText[detail.farmType] || '其他' }}</b></div>
          <div><span>面积</span><b>{{ fmtNum(detail.area, 1) }} 亩</b></div>
          <div><span>主栽作物</span><b>{{ detail.cropType || '—' }}</b></div>
          <div class="span-2"><span>地址</span><b>{{ detail.address || '—' }}</b></div>
          <div><span>建档时间</span><b>{{ fmtDate(detail.createTime) }}</b></div>
          <div><span>所属农户</span><b>USER #{{ detail.userId }}</b></div>
        </div>

        <div class="rd-section-head">
          <span><Icon name="leaf" :size="14" /> 种植批次</span>
          <em>{{ detailBatchCount }} 批 · 生长中 {{ detailGrowing }}</em>
        </div>
        <div v-if="(batchesByFarm[detail.id] || []).length" class="detail-device-list">
          <div v-for="b in batchesByFarm[detail.id]" :key="b.id" class="detail-device">
            <span class="dd-name">
              <b>{{ b.cropName }}<template v-if="b.variety"> · {{ b.variety }}</template></b>
              <small>{{ b.plantDate || '—' }} → {{ b.harvestDate || '待定' }} · {{ b.expectYield != null ? fmtNum(b.expectYield, 0) + ' kg' : '未填产量' }}</small>
            </span>
            <span class="tag" :class="b.status === 1 ? '' : 'gray'"><i class="tag-dot"></i>{{ b.status === 1 ? '生长中' : '已收获' }}</span>
          </div>
        </div>
        <div v-else class="detail-empty">该地块暂无种植批次</div>

        <div class="rd-section-head">
          <span><Icon name="device" :size="14" /> 接入设备</span>
          <em>{{ detailOnline }} / {{ detailDevices.length }} 在线</em>
        </div>
        <div v-if="detailLoading" class="detail-loading">正在同步设备与环境数据…</div>
        <div v-else-if="detailDevices.length" class="detail-device-list">
          <div v-for="d in detailDevices" :key="d.id" class="detail-device">
            <span class="dd-name"><b>{{ d.name }}</b><small>{{ d.deviceNo }} · 类型 {{ d.type }}</small></span>
            <StatusTag :type="d.status === 1 ? 'online' : 'offline'" />
          </div>
        </div>
        <div v-else class="detail-empty">该地块暂未接入设备</div>

        <div class="rd-section-head"><span><Icon name="data" :size="14" /> 最新环境数据</span><em>agri-data</em></div>
        <div v-if="detailLatest.length" class="drawer-kv">
          <div v-for="(m, i) in detailLatest" :key="i">
            <span>{{ m.metric || '指标' }}</span>
            <b>{{ fmtNum(m.value, 2) }} {{ m.unit || '' }}</b>
          </div>
        </div>
        <div v-else class="detail-empty">暂无环境采样数据</div>

        <div class="rd-section-head"><span><Icon name="sliders" :size="14" /> 告警规则</span><em>{{ detailRules.length }} 条</em></div>
        <div v-if="detailRules.length" class="detail-rule-list">
          <div v-for="r in detailRules" :key="r.id" class="drawer-rule">
            <div class="drawer-rule-head">
              <b>{{ r.metric }}</b>
              <span>{{ fmtNum(r.minValue, 1) }} ~ {{ fmtNum(r.maxValue, 1) }}</span>
            </div>
            <small>级别 {{ r.level }} · {{ r.enabled === 1 ? '启用中' : '已停用' }}</small>
          </div>
        </div>
        <div v-else class="detail-empty">该地块未配置告警规则</div>

        <div class="drawer-actions">
          <button type="button" class="btn ghost" @click="goto('/device', { farmId: detail.id })">
            <Icon name="device" :size="14" /> 设备台账
          </button>
          <button type="button" class="btn ghost" @click="goto('/data', { farmId: detail.id })">
            <Icon name="data" :size="14" /> 环境分析
          </button>
          <button type="button" class="btn ghost" @click="goto('/alert', { farmId: detail.id })">
            <Icon name="alert" :size="14" /> 告警中心
          </button>
          <button type="button" class="btn ghost" @click="goto('/market', { farmId: detail.id })">
            <Icon name="market" :size="14" /> 农品商城
          </button>
        </div>
        <p class="drawer-tip"><Icon name="info" :size="13" /> 设备、环境数据与告警规则均按 farmId 联动查询；下钻按钮会携带同一 farmId 跳转到对应页面。</p>
      </template>
      <div v-else class="empty-state"><p>请选择一个农场基地</p></div>
    </DismissPanel>
  </section>
</template>
