<script setup>
import { ref, onMounted } from 'vue';
import StatusTag from '../components/StatusTag.vue';
import * as api from '../api';
import { auth } from '../store/auth';
import { useToast } from '../composables/useToast';

const { toast } = useToast();
const farms = ref([]);
const rules = ref([]);
const records = ref([]);
const checking = ref(false);

async function load() {
  try {
    const [f, r, rec] = await Promise.all([api.listFarms(), api.listRules(), api.listRecords()]);
    farms.value = f;
    rules.value = r;
    records.value = rec;
  } catch (e) {
    toast('告警数据加载失败：' + e.message);
  }
}

function farmName(id) {
  return farms.value.find((f) => f.id === id)?.name || id;
}

async function handle(record) {
  try {
    await api.handleRecord(record.id, auth.user?.realName || '管理员');
    toast('已标记处理');
    await load();
  } catch (e) {
    toast('处理失败：' + e.message);
  }
}

async function check() {
  const farmId = farms.value[0]?.id;
  if (!farmId) return toast('暂无地块');
  checking.value = true;
  try {
    const created = await api.runCheck(farmId);
    toast(created.length ? `新增 ${created.length} 条告警` : '巡检完成，各项指标正常');
    await load();
  } catch (e) {
    toast('巡检失败：' + e.message);
  } finally {
    checking.value = false;
  }
}

onMounted(load);
</script>

<template>
  <section>
    <div class="panel">
      <h3>阈值规则</h3>
      <table>
        <thead>
          <tr><th>ID</th><th>地块</th><th>指标</th><th>下限</th><th>上限</th><th>级别</th><th>启用</th></tr>
        </thead>
        <tbody>
          <tr v-for="r in rules" :key="r.id">
            <td class="num">{{ r.id }}</td>
            <td>{{ farmName(r.farmId) }}</td>
            <td>{{ r.metric }}</td>
            <td class="num">{{ r.minValue }}</td>
            <td class="num">{{ r.maxValue }}</td>
            <td><StatusTag type="level" :level="r.level" /></td>
            <td>{{ r.enabled === 1 ? '是' : '否' }}</td>
          </tr>
          <tr v-if="!rules.length"><td colspan="7" class="empty">暂无规则</td></tr>
        </tbody>
      </table>
    </div>

    <div class="panel">
      <h3>告警记录</h3>
      <div class="bar">
        <button :disabled="checking" @click="check">
          {{ checking ? '巡检中…' : '执行规则巡检（调用数据服务）' }}
        </button>
        <span class="hint">巡检会通过 Feign 拉取各地块最新数据并比对阈值</span>
      </div>
      <table>
        <thead>
          <tr><th>时间</th><th>地块</th><th>内容</th><th>级别</th><th>状态</th><th>操作</th></tr>
        </thead>
        <tbody>
          <tr v-for="r in records" :key="r.id">
            <td>{{ r.createTime }}</td>
            <td>{{ farmName(r.farmId) }}</td>
            <td>{{ r.content }}</td>
            <td><StatusTag type="level" :level="r.level" /></td>
            <td><StatusTag type="status" :status="r.status" /></td>
            <td>
              <button v-if="r.status === 0" class="ghost" @click="handle(r)">处理</button>
              <span v-else>{{ r.handler || '-' }}</span>
            </td>
          </tr>
          <tr v-if="!records.length"><td colspan="6" class="empty">暂无告警记录</td></tr>
        </tbody>
      </table>
    </div>
  </section>
</template>
