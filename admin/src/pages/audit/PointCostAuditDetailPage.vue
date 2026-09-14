<script setup lang="ts">
import { computed, onMounted, ref, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import { ElMessage } from "element-plus";
import { ArrowLeft, RefreshRight } from "@element-plus/icons-vue";
import { api } from "@/api/core/http";
import { describeError } from "@/api/core/errors";
import { useAuthStore } from "@/stores/auth";
import { formatDateTime, formatInteger } from "@/utils/format";
import { dataOf } from "@/pages/resources/descriptors/helpers";
import type { AuditDetail, AuditItem, AuditItemPage, ItemStatus, MismatchType } from "./point-cost-audit";
import { itemStatusOptions, mismatchLabel, mismatchOptions, statusTone } from "./point-cost-audit";
import "./point-cost-audit.css";

const route = useRoute();
const router = useRouter();
const auth = useAuthStore();
const auditId = computed(() => String(route.params.id ?? ""));
const detail = ref<AuditDetail | null>(null);
const items = ref<readonly AuditItem[]>([]);
const loading = ref(false);
const error = ref("");
const pageNo = ref(1);
const pageSize = ref(20);
const total = ref(0);
const mismatchType = ref<MismatchType | "">("");
const itemStatus = ref<ItemStatus | "">("");
const dialogVisible = ref(false);
const selectedItem = ref<AuditItem | null>(null);
const resolutionStatus = ref<Exclude<ItemStatus, "OPEN">>("RESOLVED");
const reason = ref("");
const confirmation = ref("");
const reasonError = ref("");
const confirmationError = ref("");
const submitting = ref(false);

async function load(): Promise<void> {
  loading.value = true;
  error.value = "";
  try {
    const [detailResult, itemResult] = await Promise.all([
      api.GET("/api/admin/v1/point-cost-audits/{auditId}", { params: { path: { auditId: auditId.value } } }),
      api.GET("/api/admin/v1/point-cost-audits/{auditId}/items", {
        params: {
          path: { auditId: auditId.value },
          query: {
            pageNo: pageNo.value,
            pageSize: pageSize.value,
            mismatchType: mismatchType.value || undefined,
            status: itemStatus.value || undefined,
          },
        },
      }),
    ]);
    detail.value = dataOf(detailResult, "积分成本核对详情加载失败。") as AuditDetail;
    const page = dataOf(itemResult, "差异明细加载失败。") as AuditItemPage;
    items.value = page.items ?? [];
    total.value = Number(page.total ?? 0);
  } catch (reasonValue) {
    error.value = describeError(reasonValue);
  } finally {
    loading.value = false;
  }
}

function openResolution(item: AuditItem): void {
  selectedItem.value = item;
  resolutionStatus.value = "RESOLVED";
  reason.value = "";
  confirmation.value = "";
  reasonError.value = "";
  confirmationError.value = "";
  dialogVisible.value = true;
}

async function submitResolution(): Promise<void> {
  const item = selectedItem.value;
  if (!item?.itemId || !item.version) return;
  reasonError.value = reason.value.trim() ? "" : "请填写可追溯的处理原因。";
  confirmationError.value = confirmation.value.trim() === item.itemId
    ? ""
    : `输入不匹配，请完整输入“${item.itemId}”。`;
  if (reasonError.value || confirmationError.value) return;
  submitting.value = true;
  try {
    dataOf(await api.POST("/api/admin/v1/point-cost-audits/{auditId}/items/{itemId}/resolutions", {
      params: { path: { auditId: auditId.value, itemId: item.itemId } },
      body: { status: resolutionStatus.value, reason: reason.value.trim(), version: item.version },
    }), "差异处理结果保存失败。");
    ElMessage.success("处理结果已保存并记录操作管理员。");
    dialogVisible.value = false;
    await load();
  } catch (reasonValue) {
    ElMessage.error(describeError(reasonValue));
  } finally {
    submitting.value = false;
  }
}

function resetFilters(): void {
  mismatchType.value = "";
  itemStatus.value = "";
  pageNo.value = 1;
  void load();
}

watch(auditId, load);
onMounted(load);
</script>

<template>
  <section>
    <el-button :icon="ArrowLeft" text @click="router.push('/ai/point-audit')">返回核对列表</el-button>
    <header class="page-heading detail-heading">
      <div>
        <h1>{{ detail?.audit?.date ?? "核对详情" }}</h1>
        <p>查看后端固化的差异类型、关联业务编号、双方金额和处理记录。</p>
      </div>
      <div class="page-actions">
        <el-tag v-if="detail?.audit?.status" :type="statusTone(detail.audit.status)">{{ auth.labelForCode(detail.audit.status) }}</el-tag>
        <el-button :icon="RefreshRight" :loading="loading" @click="load">刷新详情</el-button>
      </div>
    </header>

    <el-alert v-if="error" :title="error" type="error" :closable="false" show-icon class="audit-error" />
    <section v-if="detail?.audit" class="surface detail-section">
      <h2>核对批次</h2>
      <dl class="audit-detail-grid">
        <div><dt>积分流水</dt><dd>{{ formatInteger(detail.audit.pointTransactionCount) }}</dd></div>
        <div><dt>AI 任务</dt><dd>{{ formatInteger(detail.audit.taskCount) }}</dd></div>
        <div><dt>上游用量</dt><dd>{{ formatInteger(detail.audit.usageRecordCount) }}</dd></div>
        <div><dt>差异笔数</dt><dd>{{ formatInteger(detail.audit.mismatchCount) }}</dd></div>
        <div><dt>差异积分</dt><dd>{{ formatInteger(detail.audit.mismatchPoints) }}</dd></div>
        <div><dt>差异成本（分）</dt><dd>{{ formatInteger(detail.audit.mismatchCostMinor) }}</dd></div>
        <div><dt>开始时间</dt><dd>{{ formatDateTime(detail.audit.startedAt) }}</dd></div>
        <div><dt>完成时间</dt><dd>{{ formatDateTime(detail.audit.completedAt) }}</dd></div>
        <div><dt>发起管理员</dt><dd class="mono">{{ detail.audit.requestedBy ?? "暂不可用" }}</dd></div>
      </dl>
      <el-alert v-if="detail.audit.failureMessage" :title="detail.audit.failureMessage" type="error" :closable="false" show-icon />
    </section>

    <div v-if="detail?.mismatchSummaries?.length" class="audit-summary" aria-label="差异类型汇总">
      <el-tag v-for="summary in detail.mismatchSummaries" :key="summary.mismatchType" type="warning" effect="light">
        {{ mismatchLabel(summary.mismatchType) }}：{{ summary.count ?? 0 }} 条，待处理 {{ summary.openCount ?? 0 }} 条
      </el-tag>
    </div>

    <div class="surface filter-surface">
      <label class="filter-field"><span>差异类型</span><el-select v-model="mismatchType" clearable placeholder="全部类型"><el-option v-for="option in mismatchOptions" :key="option.value" :label="option.label" :value="option.value" /></el-select></label>
      <label class="filter-field"><span>处理状态</span><el-select v-model="itemStatus" clearable placeholder="全部状态"><el-option v-for="option in itemStatusOptions" :key="option.value" :label="option.label" :value="option.value" /></el-select></label>
      <el-button type="primary" @click="pageNo = 1; load()">查询</el-button>
      <el-button @click="resetFilters">重置</el-button>
    </div>

    <div class="surface table-surface">
      <el-table v-loading="loading" :data="items" table-layout="auto" max-height="500">
        <el-table-column label="差异类型" min-width="220"><template #default="scope">{{ mismatchLabel(scope.row.mismatchType) }}</template></el-table-column>
        <el-table-column prop="taskId" label="任务编号" min-width="220" />
        <el-table-column label="差异积分" min-width="110"><template #default="scope">{{ formatInteger(scope.row.pointAmount) }}</template></el-table-column>
        <el-table-column label="上游成本" min-width="120"><template #default="scope">{{ formatInteger(scope.row.upstreamCostMinor) }} {{ scope.row.currency ?? "" }}</template></el-table-column>
        <el-table-column prop="resolutionReason" label="处理原因" min-width="220"><template #default="scope"><span class="audit-resolution-note">{{ scope.row.resolutionReason ?? "—" }}</span></template></el-table-column>
        <el-table-column label="状态" width="120"><template #default="scope"><el-tag :type="statusTone(scope.row.status)">{{ auth.labelForCode(scope.row.status ?? "") }}</el-tag></template></el-table-column>
        <el-table-column label="操作" width="110" fixed="right"><template #default="scope"><el-button v-if="scope.row.status === 'OPEN'" text type="primary" @click="openResolution(scope.row)">记录处理</el-button><span v-else class="muted">已记录</span></template></el-table-column>
      </el-table>
      <el-empty v-if="!loading && !items.length" description="当前筛选条件下没有差异明细" :image-size="72" />
      <footer v-if="items.length" class="pager-row"><span>共 {{ total.toLocaleString("zh-CN") }} 条</span><el-pagination v-model:current-page="pageNo" v-model:page-size="pageSize" :total="total" :page-sizes="[20, 50, 100]" layout="sizes, prev, pager, next" background @current-change="load" @size-change="load" /></footer>
    </div>

    <el-dialog v-model="dialogVisible" title="记录差异处理结果" width="min(560px, calc(100vw - 32px))" :close-on-click-modal="false">
      <el-form label-position="top">
        <el-form-item label="处理结果" required><el-select v-model="resolutionStatus"><el-option label="已解决" value="RESOLVED" /><el-option label="已确认忽略" value="IGNORED" /></el-select></el-form-item>
        <el-form-item label="处理原因" required :error="reasonError"><el-input v-model="reason" type="textarea" :rows="4" placeholder="说明核验依据、修复动作或忽略原因" @input="reasonError = ''" /></el-form-item>
        <el-form-item label="二次确认" required :error="confirmationError"><el-input v-model="confirmation" :placeholder="`请输入 ${selectedItem?.itemId ?? ''}`" @input="confirmationError = ''" /><p class="confirm-hint">请输入 <span>{{ selectedItem?.itemId }}</span> 确认处理当前差异。</p></el-form-item>
      </el-form>
      <template #footer><el-button @click="dialogVisible = false">取消</el-button><el-button type="primary" :loading="submitting" @click="submitResolution">保存处理结果</el-button></template>
    </el-dialog>
  </section>
</template>
