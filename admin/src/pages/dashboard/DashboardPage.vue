<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from "vue";
import { RefreshRight, Warning } from "@element-plus/icons-vue";
import { describeError } from "@/api/core/errors";
import { loadDashboard, type DashboardData, type DashboardRange } from "@/api/modules/dashboard";
import { fallback, formatFen, formatInteger } from "@/utils/format";

const data = ref<DashboardData | null>(null);
const loading = ref(true);
const error = ref("");
const range = ref<DashboardRange>("LAST_7_DAYS");
const refreshedAt = ref<Date | null>(null);

const metrics = computed(() =>
  data.value
    ? [
        {
          label: "累计用户数",
          value: formatInteger(data.value.summary.totalUsers),
          note: `今日新增 ${formatInteger(data.value.summary.todayNewUsers)}`,
        },
        {
          label: "今日充值金额",
          value: formatFen(data.value.summary.todayRechargeAmount),
          note: `本月累计 ${formatFen(data.value.summary.monthRechargeAmount)}`,
        },
        {
          label: "今日积分消耗",
          value: formatInteger(data.value.summary.todayPointConsumption),
          note: `较昨日 ${fallback(data.value.summary.yesterdayPointComparison)}`,
        },
        {
          label: "今日上游 AI 实际成本",
          value: formatFen(data.value.summary.todayUpstreamCost),
          note: "按供应商分别记录，不合并币种",
        },
        {
          label: "今日任务与成功率",
          value: `${formatInteger(data.value.summary.todayTaskCount)} / ${fallback(data.value.summary.todayTaskSuccessRate)}`,
          note: "任务成功率来自真实任务状态",
        },
        {
          label: "AI 服务账户余额预警",
          value: fallback(data.value.summary.lowestServiceName),
          note: `最低余额 ${fallback(data.value.summary.lowestServiceBalance)}`,
        },
      ]
    : [],
);

async function load(): Promise<void> {
  loading.value = true;
  error.value = "";
  try {
    data.value = await loadDashboard(range.value);
    refreshedAt.value = new Date();
  } catch (reason) {
    error.value = describeError(reason);
  } finally {
    loading.value = false;
  }
}

function handleGlobalRefresh(): void {
  void load();
}
onMounted(() => {
  window.addEventListener("dongclaw:refresh-page", handleGlobalRefresh);
  void load();
});
onBeforeUnmount(() => window.removeEventListener("dongclaw:refresh-page", handleGlobalRefresh));
</script>

<template>
  <section>
    <header class="page-heading">
      <div>
        <h1>经营仪表盘</h1>
        <p>查看整体经营与运行情况。充值金额、用户积分和上游 AI 成本保持独立口径，不在前端自行折算。</p>
      </div>
      <div class="page-actions">
        <span class="muted">{{ refreshedAt ? `刷新 ${refreshedAt.toLocaleTimeString("zh-CN")}` : "尚未刷新" }}</span
        ><el-button :icon="RefreshRight" :loading="loading" @click="load">刷新数据</el-button>
      </div>
    </header>

    <div v-if="loading && !data" class="surface state-panel">
      <el-skeleton :rows="8" animated />
    </div>
    <div v-else-if="error && !data" class="surface state-panel">
      <div>
        <el-icon><Warning /></el-icon>
        <h2>经营数据没有加载成功</h2>
        <p>{{ error }}</p>
        <el-button type="primary" @click="load">重新加载</el-button>
      </div>
    </div>
    <template v-else-if="data">
      <div class="metric-grid">
        <article v-for="metric in metrics" :key="metric.label" class="surface metric-card">
          <h2>{{ metric.label }}</h2>
          <strong>{{ metric.value }}</strong>
          <p>{{ metric.note }}</p>
        </article>
      </div>

      <div class="dashboard-grid">
        <section class="surface dashboard-panel">
          <header>
            <h2>经营趋势</h2>
            <el-segmented
              v-model="range"
              :options="[
                { label: '今日', value: 'TODAY' },
                { label: '最近 7 天', value: 'LAST_7_DAYS' },
                { label: '最近 30 天', value: 'LAST_30_DAYS' },
                { label: '本月', value: 'THIS_MONTH' },
              ]"
              @change="load"
            />
          </header>
          <el-table :data="data.businessTrends" table-layout="fixed">
            <el-table-column prop="time" label="日期" min-width="120" />
            <el-table-column label="充值金额" min-width="130"
              ><template #default="scope">{{ formatFen(scope.row.rechargeAmount) }}</template></el-table-column
            >
            <el-table-column label="已消费积分折算" min-width="150"
              ><template #default="scope">{{ formatFen(scope.row.consumedPointValue) }}</template></el-table-column
            >
            <el-table-column label="上游实际成本" min-width="140"
              ><template #default="scope">{{ formatFen(scope.row.upstreamCost) }}</template></el-table-column
            >
            <el-table-column label="经营差额" min-width="120"
              ><template #default="scope">{{ formatFen(scope.row.operatingDifference) }}</template></el-table-column
            >
          </el-table>
          <p class="muted">后端返回空值时显示“暂不可用”，前端不根据积分自行估算收入。</p>
        </section>

      </div>

      <div class="dashboard-grid">
        <section class="surface dashboard-panel">
          <header><h2>用户与任务趋势</h2></header>
          <el-table :data="data.userTaskTrends"
            ><el-table-column prop="time" label="日期" min-width="110" /><el-table-column prop="newUsers" label="新增用户" /><el-table-column
              prop="activeUsers"
              label="活跃用户" /><el-table-column prop="totalTasks" label="任务数" /><el-table-column prop="successRate" label="成功率" /><el-table-column
              prop="averageDuration"
              label="平均耗时"
          /></el-table>
        </section>
        <section class="surface dashboard-panel">
          <header><h2>官方 dong虾排行</h2></header>
          <el-table :data="data.rankings"
            ><el-table-column prop="rank" label="#" width="52" /><el-table-column prop="name" label="dong虾" min-width="120" /><el-table-column
              prop="tasks"
              label="任务"
            /><el-table-column prop="successRate" label="成功率" /><el-table-column label="成本"
              ><template #default="scope">{{ formatFen(scope.row.upstreamCost) }}</template></el-table-column
            ></el-table
          >
        </section>
      </div>
    </template>
  </section>
</template>
