<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from "vue";
import { useRoute } from "vue-router";
import { DocumentRemove, MoreFilled, RefreshRight, Warning } from "@element-plus/icons-vue";
import { describeError } from "@/api/core/errors";
import type { PageKey } from "@/config/navigation";
import { useAuthStore } from "@/stores/auth";
import { resourceDefinitions } from "./resource-definitions";
import type { DisplayRow, DisplayTone, ResourceAction, ResourceDefinition } from "./display";
import ResourceActionDialog from "./components/ResourceActionDialog.vue";

const props = defineProps<{ readonly pageKey: PageKey }>();
const route = useRoute();
const auth = useAuthStore();
const definition = computed<ResourceDefinition>(() => {
  const resolved = resourceDefinitions[props.pageKey];
  if (!resolved) throw new Error(`页面定义不存在：${props.pageKey}`);
  return resolved;
});
const activeView = ref("");
const rows = ref<readonly DisplayRow[]>([]);
const loading = ref(false);
const error = ref("");
const pageNo = ref(1);
const pageSize = ref(20);
const total = ref(0);
const refreshedAt = ref<Date | null>(null);
const filters = reactive({ keyword: "", status: "" });
const actionDialogVisible = ref(false);
const activeAction = ref<ResourceAction | null>(null);
const activeRow = ref<DisplayRow | undefined>();
const technicalColumn = /(?:编号|ID|Id|Key|键|代码|编码)$/;

const view = computed(() => definition.value.views.find((item) => item.key === activeView.value) ?? definition.value.views[0]);
const tableColumns = computed(() => (view.value?.columns ?? [])
  .map((label, sourceIndex) => ({ label, sourceIndex }))
  .filter((column) => !technicalColumn.test(column.label)));
const toneType = {
  success: "success",
  warning: "warning",
  danger: "danger",
  info: "info",
  neutral: "info",
} as const;
function tagType(tone?: DisplayTone): "success" | "warning" | "danger" | "info" {
  return toneType[tone ?? "neutral"];
}

async function load(): Promise<void> {
  if (!view.value) return;
  loading.value = true;
  error.value = "";
  try {
    const result = await view.value.load({
      pageNo: pageNo.value,
      pageSize: pageSize.value,
      keyword: filters.keyword.trim() || undefined,
      status: filters.status || undefined,
    });
    rows.value = result.rows;
    pageNo.value = result.pageNo;
    pageSize.value = result.pageSize;
    total.value = result.total;
    refreshedAt.value = new Date();
  } catch (reason) {
    rows.value = [];
    error.value = describeError(reason);
  } finally {
    loading.value = false;
  }
}

function reset(): void {
  filters.keyword = "";
  filters.status = "";
  pageNo.value = 1;
  void load();
}

function handleGlobalRefresh(): void {
  void load();
}

function rowActions(row: DisplayRow): readonly ResourceAction[] {
  return view.value?.rowActions?.filter((action) => action.visible?.(row) ?? true) ?? [];
}

function openAction(action: ResourceAction, row?: DisplayRow): void {
  activeAction.value = action;
  activeRow.value = row;
  actionDialogVisible.value = true;
}
watch(
  () => props.pageKey,
  () => {
    activeView.value = definition.value.views[0]?.key ?? "";
    filters.keyword = typeof route.query.keyword === "string" ? route.query.keyword : "";
    filters.status = "";
    pageNo.value = 1;
    void load();
  },
  { immediate: true },
);
watch(activeView, () => {
  pageNo.value = 1;
  void load();
});
watch(
  () => route.query.keyword,
  (keyword) => {
    filters.keyword = typeof keyword === "string" ? keyword : "";
    pageNo.value = 1;
    void load();
  },
);
onMounted(() => window.addEventListener("dongclaw:refresh-page", handleGlobalRefresh));
onBeforeUnmount(() => window.removeEventListener("dongclaw:refresh-page", handleGlobalRefresh));
</script>

<template>
  <section>
    <header class="page-heading">
      <div>
        <h1>{{ definition.title }}</h1>
        <p>{{ definition.description }}</p>
      </div>
      <div class="page-actions">
        <span class="muted">{{ refreshedAt ? `刷新 ${refreshedAt.toLocaleTimeString("zh-CN")}` : "尚未刷新" }}</span
        ><el-button v-for="action in view.actions" :key="action.key" :type="action.tone" @click="openAction(action)">{{ action.label }}</el-button
        ><el-button :icon="RefreshRight" :loading="loading" @click="load">刷新数据</el-button>
      </div>
    </header>

    <el-alert v-if="definition.notice" :title="definition.notice" type="warning" :closable="false" show-icon class="resource-notice" />
    <el-tabs v-if="definition.views.length > 1" v-model="activeView" class="resource-tabs"
      ><el-tab-pane v-for="item in definition.views" :key="item.key" :name="item.key" :label="item.label"
    /></el-tabs>

    <div class="surface filter-surface">
      <label class="filter-field"
        ><span>关键词</span
        ><el-input
          v-model="filters.keyword"
          clearable
          :placeholder="view.keywordPlaceholder ?? '输入名称、手机号或业务单号'"
          @keyup.enter="
            pageNo = 1;
            load();
          "
      /></label>
      <label v-if="view.statusOptions?.length" class="filter-field"
        ><span>状态</span
        ><el-select v-model="filters.status" clearable placeholder="全部状态"
          ><el-option v-for="option in view.statusOptions" :key="option.value" :label="option.label" :value="option.value" /></el-select
      ></label>
      <el-button
        type="primary"
        @click="
          pageNo = 1;
          load();
        "
        >查询</el-button
      ><el-button @click="reset">重置筛选</el-button>
    </div>

    <div v-if="error" class="surface state-panel">
      <div>
        <el-icon><Warning /></el-icon>
        <h2>数据没有加载成功</h2>
        <p>{{ error }}</p>
        <el-button type="primary" @click="load">重新加载</el-button>
      </div>
    </div>
    <div v-else class="surface table-surface">
      <el-table v-loading="loading" :data="rows" table-layout="auto" height="calc(100vh - 352px)">
        <el-table-column v-for="(column, index) in tableColumns" :key="column.label" :label="column.label" min-width="140"
          ><template #default="scope"
            ><span v-if="index !== 0">{{ scope.row.cells[column.sourceIndex] }}</span
            ><span v-else-if="scope.row.avatar" class="table-identity"
              ><img :src="scope.row.avatar.src" :alt="scope.row.avatar.alt" loading="lazy" />
              <RouterLink v-if="scope.row.detailPath" class="table-link" :to="scope.row.detailPath">{{ scope.row.cells[column.sourceIndex] }}</RouterLink>
              <span v-else>{{ scope.row.cells[column.sourceIndex] }}</span></span
            ><RouterLink v-else-if="scope.row.detailPath" class="table-link" :to="scope.row.detailPath">{{ scope.row.cells[column.sourceIndex] }}</RouterLink
            ><span v-else>{{ scope.row.cells[column.sourceIndex] }}</span></template
          ></el-table-column
        >
        <el-table-column label="状态" width="118" fixed="right"
          ><template #default="scope"
            ><el-tag v-if="scope.row.status" class="status-tag" :type="tagType(scope.row.statusTone)" effect="light">{{ auth.labelForCode(scope.row.status) }}</el-tag
            ><span v-else class="muted">—</span></template
          ></el-table-column
        >
        <el-table-column v-if="view.rowActions?.length" label="操作" width="110" fixed="right">
          <template #default="scope">
            <el-dropdown
              v-if="rowActions(scope.row).length"
              trigger="click"
              @command="
                (key: string) =>
                  openAction(
                    rowActions(scope.row).find((item) => item.key === key)!,
                    scope.row,
                  )
              "
            >
              <el-button text :icon="MoreFilled">操作</el-button>
              <template #dropdown>
                <el-dropdown-menu
                  ><el-dropdown-item v-for="action in rowActions(scope.row)" :key="action.key" :command="action.key">{{ action.label }}</el-dropdown-item></el-dropdown-menu
                >
              </template>
            </el-dropdown>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
      </el-table>
      <div v-if="!loading && rows.length === 0" class="state-panel">
        <div>
          <el-icon><DocumentRemove /></el-icon>
          <h2>{{ view.emptyTitle ?? "当前没有数据" }}</h2>
          <p>{{ view.emptyDescription ?? "没有符合当前筛选条件的记录，可以调整筛选后重新查询。" }}</p>
        </div>
      </div>
      <footer v-if="rows.length" class="pager-row">
        <span>共 {{ total.toLocaleString("zh-CN") }} 条</span
        ><el-pagination
          v-model:current-page="pageNo"
          v-model:page-size="pageSize"
          :total="total"
          :page-sizes="[20, 50, 100]"
          layout="sizes, prev, pager, next"
          background
          @current-change="load"
          @size-change="
            pageNo = 1;
            load();
          "
        />
      </footer>
    </div>

    <ResourceActionDialog v-model="actionDialogVisible" :action="activeAction" :row="activeRow" @success="load" />
  </section>
</template>
