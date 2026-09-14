<script setup lang="ts">
import { onMounted, ref } from "vue";
import { ElMessage } from "element-plus";
import { RefreshRight, Warning } from "@element-plus/icons-vue";
import { api } from "@/api/core/http";
import { describeError } from "@/api/core/errors";
import { useAuthStore } from "@/stores/auth";
import { formatDateTime, formatInteger } from "@/utils/format";
import { dataOf } from "@/pages/resources/descriptors/helpers";
import type { Audit, AuditPage } from "./point-cost-audit";
import { statusTone, yesterday } from "./point-cost-audit";
import "./point-cost-audit.css";

const auth = useAuthStore();
const rows = ref<readonly Audit[]>([]);
const loading = ref(false);
const submitting = ref(false);
const error = ref("");
const date = ref(yesterday());
const pageNo = ref(1);
const pageSize = ref(20);
const total = ref(0);

async function load(): Promise<void> {
  loading.value = true;
  error.value = "";
  try {
    const result = await api.GET("/api/admin/v1/point-cost-audits", {
      params: { query: { pageNo: pageNo.value, pageSize: pageSize.value, sortBy: "createdAt", sortDirection: "DESC" } },
    });
    const page = dataOf(result, "积分成本核对批次加载失败。") as AuditPage;
    rows.value = page.items ?? [];
    total.value = Number(page.total ?? 0);
  } catch (reason) {
    error.value = describeError(reason);
  } finally {
    loading.value = false;
  }
}

async function createAudit(): Promise<void> {
  if (!date.value) {
    ElMessage.warning("请选择需要核对的业务日期。");
    return;
  }
  submitting.value = true;
  try {
    dataOf(await api.POST("/api/admin/v1/point-cost-audits", { body: { date: date.value } }), "积分成本核对任务创建失败。");
    ElMessage.success("核对任务已创建，系统正在按真实记录执行。");
    pageNo.value = 1;
    await load();
  } catch (reason) {
    ElMessage.error(describeError(reason));
  } finally {
    submitting.value = false;
  }
}

onMounted(load);
</script>

<template>
  <section>
    <header class="page-heading">
      <div>
        <h1>积分成本核对</h1>
        <p>由后端按 Asia/Shanghai 业务日期逐笔比对积分流水、AI 任务结算和上游用量成本。</p>
      </div>
      <div class="page-actions">
        <el-button :icon="RefreshRight" :loading="loading" @click="load">刷新批次</el-button>
      </div>
    </header>

    <el-alert
      title="核对结论只来自后端固化的批次与差异明细；本页不会在浏览器中拼接原始列表。"
      type="info"
      :closable="false"
      show-icon
      class="resource-notice"
    />
    <div class="surface audit-toolbar">
      <label class="audit-toolbar__field">
        <span>核对业务日期</span>
        <el-date-picker v-model="date" type="date" value-format="YYYY-MM-DD" :clearable="false" placeholder="选择日期" />
      </label>
      <el-button type="primary" :loading="submitting" @click="createAudit">开始核对</el-button>
      <span class="muted">默认选择昨天，避免当天仍在写入的任务造成边界波动。</span>
    </div>

    <el-alert v-if="error" :title="error" type="error" :closable="false" show-icon class="audit-error" />
    <div class="surface table-surface">
      <el-table v-loading="loading" :data="rows" table-layout="auto" height="calc(100vh - 390px)">
        <el-table-column label="业务日期" min-width="130">
          <template #default="scope">
            <RouterLink class="table-link" :to="`/ai/point-audit/${scope.row.auditId}`">{{ scope.row.date }}</RouterLink>
          </template>
        </el-table-column>
        <el-table-column label="积分流水" min-width="110"><template #default="scope">{{ formatInteger(scope.row.pointTransactionCount) }}</template></el-table-column>
        <el-table-column label="AI 任务" min-width="100"><template #default="scope">{{ formatInteger(scope.row.taskCount) }}</template></el-table-column>
        <el-table-column label="上游用量" min-width="100"><template #default="scope">{{ formatInteger(scope.row.usageRecordCount) }}</template></el-table-column>
        <el-table-column label="差异笔数" min-width="100"><template #default="scope">{{ formatInteger(scope.row.mismatchCount) }}</template></el-table-column>
        <el-table-column label="差异积分" min-width="100"><template #default="scope">{{ formatInteger(scope.row.mismatchPoints) }}</template></el-table-column>
        <el-table-column label="差异成本（分）" min-width="125"><template #default="scope">{{ formatInteger(scope.row.mismatchCostMinor) }}</template></el-table-column>
        <el-table-column label="开始时间" min-width="175"><template #default="scope">{{ formatDateTime(scope.row.startedAt) }}</template></el-table-column>
        <el-table-column label="状态" width="150" fixed="right">
          <template #default="scope"><el-tag :type="statusTone(scope.row.status)">{{ auth.labelForCode(scope.row.status ?? "") }}</el-tag></template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!loading && !rows.length" description="尚无核对批次，可选择日期开始第一次核对" :image-size="72" />
      <footer v-if="rows.length" class="pager-row">
        <span>共 {{ total.toLocaleString("zh-CN") }} 条</span>
        <el-pagination v-model:current-page="pageNo" v-model:page-size="pageSize" :total="total" :page-sizes="[20, 50, 100]" layout="sizes, prev, pager, next" background @current-change="load" @size-change="load" />
      </footer>
    </div>
  </section>
</template>
