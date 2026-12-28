<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import PageHead from '../components/PageHead.vue';
import StatCard from '../components/StatCard.vue';
import DismissPanel from '../components/DismissPanel.vue';
import VariableProgress from '../components/VariableProgress.vue';
import Icon from '../components/Icon.vue';
import * as api from '../api';
import { useToast } from '../composables/useToast';
import { trackTask } from '../composables/useTasks';
import { farmTypeText, fmtDate, fmtNum } from '../utils/format';

const route = useRoute();
const router = useRouter();
const { toast } = useToast();

const farms = ref([]);
const batchesByFarm = reactive({});
const selectedFarmId = ref(null);
const loading = ref(true);
const showCreate = ref(false);
const creating = ref(false);

const form = reactive({
  cropName: '',
  variety: '',
  plantDate: new Date().toISOString().slice(0, 10),
  harvestDate: '',
  expectYield: '',
  status: 1
});

const selectedFarm = computed(() => farms.value.find((f) => String(f.id) === String(selectedFarmId.value)) || null);
const selectedBatches = computed(() => batchesByFarm[selectedFarmId.value] || []);
const allBatches = computed(() => Object.values(batchesByFarm).flat());
const growingCount = computed(() => allBatches.value.filter((b) => b.status === 1).length);
const totalArea = computed(() => farms.value.reduce((s, f) => s + Number(f.area || 0), 0));
const cropCount = computed(() => new Set(farms.value.map((f) => f.cropType).filter(Boolean)).size);

async function loadBatches(farmId, { silent = false } = {}) {
  try {
    const list = await api.listBatches(farmId);
    batchesByFarm[farmId] = list || [];
  } catch (e) {
    if (!silent) toast('批次加载失败：' + e.message, 'error');
  }
}

async function loadAll(showLoading = false) {
  if (showLoading) loading.value = true;
  try {
    farms.value = (await api.listFarms()) || [];
    await Promise.all(farms.value.map((f) => loadBatches(f.id, { silent: true })));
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

function selectFarm(f) {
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

function openCreate() {
  Object.assign(form, {
    cropName: selectedFarm.value?.cropType || '',
    variety: '',
    plantDate: new Date().toISOString().slice(0, 10),
    harvestDate: '',
    expectYield: '',
    status: 1
  });
  showCreate.value = true;
}

async function submitCreate() {
  if (creating.value || !selectedFarm.value) return;
  if (!form.cropName.trim()) return toast('请填写作物名称', 'warn');
  creating.value = true;
  try {
    const created = await trackTask(
      {
        title: `新增种植批次 · ${form.cropName}`,
        subtitle: `${selectedFarm.value.name} · agri-farm`,
        service: 'agri-farm',
        kind: 'sync',
        route: '/farm',
        query: { farmId: String(selectedFarm.value.id) },
        steps: ['agri-farm · 校验地块与作物', 'agri-farm · 写入种植批次', '本地 · 刷新批次时间线'],
        completeMessage: '种植批次已创建'
      },
      async ({ update }) => {
        update(34);
        const res = await api.createBatch({
          farmId: selectedFarm.value.id,
          cropName: form.cropName.trim(),
          variety: form.variety.trim() || null,
          plantDate: form.plantDate || null,
          harvestDate: form.harvestDate || null,
          expectYield: form.expectYield !== '' ? Number(form.expectYield) : null,
          status: Number(form.status)
        });
        update(78);
        await loadBatches(selectedFarm.value.id);
        update(94);
        return res;
      }
    );
    showCreate.value = false;
    toast(`批次「${created.cropName}」已创建`, 'success');
  } catch (e) {
    toast('创建失败：' + e.message, 'error');
  } finally {
    creating.value = false;
  }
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
        <button type="button" class="btn ghost" @click="refresh"><Icon name="refresh" :size="15" />同步数据</button>
        <button type="button" class="btn primary" @click="openCreate"><Icon name="plus" :size="15" />新增批次</button>
      </template>
    </PageHead>

    <div class="cards cards-4">
      <StatCard label="农场基地" icon="farm" :value="farms.length" unit="个" :sub="`覆盖 ${cropCount} 类主栽作物`" :delay="0" />
      <StatCard label="基地总面积" icon="layers" tone="blue" :value="fmtNum(totalArea, 1)" unit="亩" :sub="`平均 ${farms.length ? fmtNum(totalArea / farms.length, 1) : '0.0'} 亩 / 基地`" :delay="50" />
      <StatCard label="种植批次" icon="leaf" tone="amber" :value="allBatches.length" unit="批" :progress="allBatches.length ? Math.round((growingCount / allBatches.length) * 100) : 0" stage="running" :sub="`生长中 ${growingCount} · 已收获 ${allBatches.length - growingCount}`" :delay="100" />
      <StatCard label="当前基地" icon="target" :value="selectedFarm ? fmtNum(selectedFarm.area, 1) : '-'" unit="亩" :sub="selectedFarm?.name || '请选择基地'" :delay="150" />
    </div>

    <div class="farm-layout">
      <div class="farm-grid">
        <article
          v-for="(f, i) in farms"
          :key="f.id"
          class="farm-card"
          :class="{ active: String(f.id) === String(selectedFarmId) }"
          v-spring-reveal="{ delay: i * 55, y: 16, scale: 0.985 }"
          v-spring-hover="{ y: -3, scale: 1.01 }"
          tabindex="0"
          role="button"
          @click="selectFarm(f)"
          @keydown.enter="selectFarm(f)"
        >
          <div class="fc-visual" :class="`ft-${f.farmType || 0}`">
            <span class="fc-pattern" aria-hidden="true"></span>
            <span class="fc-type">{{ farmTypeText[f.farmType] || '其他' }}</span>
            <span class="fc-glyph"><Icon name="leaf" :size="34" /></span>
            <span v-if="String(f.id) === String(selectedFarmId)" class="fc-current"><i></i>当前查看</span>
          </div>
          <div class="fc-body">
            <h4>{{ f.name }}</h4>
            <p class="fc-addr"><Icon name="map-pin" :size="12" />{{ f.address || '暂无地址信息' }}</p>
            <div class="fc-stats">
              <span><b>{{ f.cropType || '-' }}</b><em>主栽作物</em></span>
              <span><b>{{ fmtNum(f.area, 1) }}</b><em>亩</em></span>
              <span><b>{{ (batchesByFarm[f.id] || []).length }}</b><em>批次</em></span>
            </div>
          </div>
        </article>
        <div v-if="!farms.length && !loading" class="empty-state span-all"><p>暂无农场基地数据</p></div>
      </div>

      <aside class="panel batch-panel" v-spring-reveal="{ delay: 100, y: 16 }">
        <template v-if="selectedFarm">
          <div class="panel-head">
            <div>
              <span class="snap-eyebrow">PLANTING BATCHES · FARM #{{ selectedFarm.id }}</span>
              <h3>{{ selectedFarm.name }}</h3>
              <p>{{ selectedFarm.cropType || '—' }} · {{ fmtNum(selectedFarm.area, 1) }} 亩 · {{ farmTypeText[selectedFarm.farmType] || '其他' }}</p>
            </div>
            <button type="button" class="icon-btn soft" title="新增批次" aria-label="新增批次" @click="openCreate">
              <Icon name="plus" :size="16" />
            </button>
          </div>
          <div class="batch-list">
            <article
              v-for="(b, i) in selectedBatches"
              :key="b.id"
              class="batch-card"
              :class="{ done: b.status !== 1 }"
              v-spring-reveal="{ delay: i * 55, y: 14, scale: 0.985 }"
            >
              <div class="bc-head">
                <div class="bc-title">
                  <span class="bc-ico"><Icon name="leaf" :size="15" /></span>
                  <div>
                    <b>{{ b.cropName }}</b>
                    <small>{{ b.variety || '未登记品种' }} · 批次 #{{ b.id }}</small>
                  </div>
                </div>
                <span class="tag" :class="b.status === 1 ? '' : 'gray'"><i class="tag-dot"></i>{{ b.status === 1 ? '生长中' : '已收获' }}</span>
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
            </article>
            <div v-if="!selectedBatches.length" class="empty-state">
              <Icon name="leaf" :size="24" />
              <p>该基地暂无种植批次，点击右上角「+」新增。</p>
            </div>
          </div>
        </template>
        <div v-else class="empty-state"><p>请选择一个农场基地</p></div>
      </aside>
    </div>

    <DismissPanel
      v-model:open="showCreate"
      side="center"
      title="新增种植批次"
      eyebrow="AGRI-FARM · COMMAND"
      :subtitle="selectedFarm ? `归属基地：${selectedFarm.name}` : ''"
      width="540px"
    >
      <form class="parcel-form" @submit.prevent="submitCreate">
        <div class="form-grid">
          <label class="field">
            <span>作物名称 <b>*</b></span>
            <input v-model="form.cropName" type="text" placeholder="番茄 / 黄瓜 / 生菜" maxlength="30" />
          </label>
          <label class="field">
            <span>品种</span>
            <input v-model="form.variety" type="text" placeholder="普罗旺斯 / 津优 35" maxlength="30" />
          </label>
          <label class="field">
            <span>播种日期</span>
            <input v-model="form.plantDate" type="date" />
          </label>
          <label class="field">
            <span>预计收获日期</span>
            <input v-model="form.harvestDate" type="date" />
          </label>
          <label class="field">
            <span>预计产量（kg）</span>
            <input v-model="form.expectYield" type="number" min="0" step="10" placeholder="6000" />
          </label>
          <label class="field">
            <span>批次状态</span>
            <select v-model="form.status">
              <option :value="1">生长中</option>
              <option :value="0">已收获</option>
            </select>
          </label>
        </div>
        <div class="form-foot">
          <span class="form-hint"><Icon name="info" :size="13" />创建后写入 agri-farm 批次档案，并同步到当前基地时间线。</span>
          <div class="form-actions">
            <button type="button" class="btn ghost" @click="showCreate = false">取消</button>
            <button type="submit" class="btn primary" :disabled="creating">
              <Icon name="check" :size="15" /> {{ creating ? '保存中…' : '保存批次' }}
            </button>
          </div>
        </div>
      </form>
    </DismissPanel>
  </section>
</template>
