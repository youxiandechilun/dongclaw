<script setup lang="ts">
import { computed, onMounted, ref, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import { ArrowLeft, RefreshRight, Warning } from "@element-plus/icons-vue";
import { ElMessage } from "element-plus";
import { ApiError, describeError } from "@/api/core/errors";
import { useAuthStore } from "@/stores/auth";
import { createActionValues } from "@/utils/idempotency";
import { detailDefinitions } from "./detail-definitions";
import type { DetailAction, DetailData, DetailKey, DetailTable } from "./detail-types";

const props = defineProps<{ readonly detailKey: DetailKey }>();
const route = useRoute();
const router = useRouter();
const auth = useAuthStore();
const data = ref<DetailData | null>(null);
const loading = ref(true);
const error = ref("");
const dialogVisible = ref(false);
const activeAction = ref<DetailAction | null>(null);
const actionValues = ref(new Map<string, string>());
const confirmation = ref("");
const confirmationError = ref("");
const fieldErrors = ref(new Map<string, string>());
const formError = ref("");
const actionSubmitting = ref(false);
const id = computed(() => String(route.params.id ?? ""));
const expectedConfirmation = computed(() => activeAction.value?.confirmationText?.trim() ?? "");
const technicalLabel = /(?:编号|ID|Id|Key|键|代码|编码)$/;
function visibleItems(items: DetailData["sections"][number]["items"]) {
  return items.filter((item) => !technicalLabel.test(item.label));
}
function visibleColumns(table: DetailTable) {
  return table.columns.map((label, sourceIndex) => ({ label, sourceIndex }))
    .filter((column) => !technicalLabel.test(column.label));
}
const tagType = computed(
  () =>
    (
      ({
        success: "success",
        warning: "warning",
        danger: "danger",
        info: "info",
        neutral: "info",
      }) as const
    )[data.value?.statusTone ?? "neutral"],
);

async function load(): Promise<void> {
  loading.value = true;
  error.value = "";
  try {
    const definition = detailDefinitions[props.detailKey];
    if (!definition) throw new Error(`详情定义不存在：${props.detailKey}`);
    data.value = await definition.load(id.value);
  } catch (reason) {
    error.value = describeError(reason);
  } finally {
    loading.value = false;
  }
}

function openAction(action: DetailAction): void {
  activeAction.value = action;
  actionValues.value = createActionValues(action.fields.map((field) => [field.key, ""] as const));
  confirmation.value = "";
  confirmationError.value = "";
  fieldErrors.value = new Map();
  formError.value = "";
  dialogVisible.value = true;
}

function tableHasActions(table: DetailTable): boolean {
  return table.rows.some((row) => row.actions?.length);
}

function updateValue(key: string, value: string): void {
  const next = new Map(actionValues.value);
  next.set(key, value);
  actionValues.value = next;
  if (fieldErrors.value.has(key)) {
    const errors = new Map(fieldErrors.value);
    errors.delete(key);
    fieldErrors.value = errors;
  }
}

async function executeAction(): Promise<void> {
  const action = activeAction.value;
  if (!action) return;
  formError.value = "";
  fieldErrors.value = new Map(action.fields
    .filter((field) => field.required && !actionValues.value.get(field.key)?.trim())
    .map((field) => [field.key, `请填写${field.label}。`] as const));
  if (fieldErrors.value.size) {
    formError.value = "请检查标红的必填项后再提交。";
    return;
  }
  if (expectedConfirmation.value && confirmation.value.trim() !== expectedConfirmation.value) {
    confirmationError.value = `输入不匹配，请完整输入“${expectedConfirmation.value}”。`;
    return;
  }
  actionSubmitting.value = true;
  try {
    const successMessage = await action.execute(actionValues.value);
    ElMessage.success(successMessage ?? `${action.label}已执行。`);
    dialogVisible.value = false;
    await load();
  } catch (reason) {
    formError.value = describeError(reason);
    if (reason instanceof ApiError) {
      const keys = new Set(action.fields.map((field) => field.key));
      fieldErrors.value = new Map(reason.fields.flatMap((item) => {
        const parts = item.field?.replaceAll("[", ".").replaceAll("]", "").split(".") ?? [];
        const key = [...parts].reverse().find((part) => keys.has(part));
        return key ? [[key, item.message ?? reason.message] as const] : [];
      }));
    }
    if (!fieldErrors.value.size) ElMessage.error(formError.value);
  } finally {
    actionSubmitting.value = false;
  }
}

watch(() => [props.detailKey, id.value], load);
onMounted(load);
</script>

<template>
  <section>
    <el-button :icon="ArrowLeft" text @click="router.push(data?.backPath ?? '/')">返回列表</el-button>
    <header class="page-heading detail-heading">
      <div>
        <h1>{{ data?.title ?? "详情" }}</h1>
        <p>{{ data?.description }}</p>
        <div v-if="data" class="detail-identity">
          <el-tag :type="tagType" effect="light">{{ auth.labelForCode(data.status) }}</el-tag>
        </div>
      </div>
      <div class="page-actions">
        <el-button :icon="RefreshRight" :loading="loading" @click="load">刷新详情</el-button>
        <el-button v-for="action in data?.actions" :key="action.key" :type="action.tone" @click="openAction(action)">{{ action.label }}</el-button>
      </div>
    </header>

    <div v-if="loading && !data" class="surface state-panel">
      <el-skeleton :rows="8" animated />
    </div>
    <div v-else-if="error" class="surface state-panel">
      <div>
        <el-icon><Warning /></el-icon>
        <h2>详情没有加载成功</h2>
        <p>{{ error }}</p>
        <el-button type="primary" @click="load">重新加载</el-button>
      </div>
    </div>
    <div v-else-if="data" class="detail-grid">
      <section v-for="section in data.sections" :key="section.title" class="surface detail-section">
        <h2>{{ section.title }}</h2>
        <dl>
          <div v-for="item in visibleItems(section.items)" :key="item.label">
            <dt>{{ item.label }}</dt>
            <dd :class="{ mono: /编号|摘要|版本/.test(item.label) }">
              {{ item.value }}
            </dd>
          </div>
        </dl>
      </section>
      <section v-if="data.actions.length === 0" class="surface detail-section">
        <h2>当前允许操作</h2>
        <p class="muted">后端状态与当前资源能力未开放额外操作，本页仅查看。</p>
      </section>
    </div>

    <section v-if="data?.tables?.length" class="surface detail-related">
      <h2>关联业务记录</h2>
      <el-tabs>
        <el-tab-pane v-for="table in data.tables" :key="table.key" :label="`${table.title}（${table.total}）`">
          <el-table :data="table.rows" table-layout="auto" max-height="420">
            <el-table-column v-for="(column, index) in visibleColumns(table)" :key="column.label" :label="column.label" min-width="140">
              <template #default="scope">
                <RouterLink v-if="index === 0 && scope.row.detailPath" class="table-link" :to="scope.row.detailPath">{{ scope.row.cells[column.sourceIndex] }}</RouterLink>
                <span v-else>{{ scope.row.cells[column.sourceIndex] }}</span>
              </template>
            </el-table-column>
            <el-table-column v-if="tableHasActions(table)" label="操作" min-width="150" fixed="right">
              <template #default="scope">
                <el-button v-for="action in scope.row.actions" :key="action.key" text :type="action.tone" @click="openAction(action)">{{ action.label }}</el-button>
                <span v-if="!scope.row.actions?.length" class="muted">—</span>
              </template>
            </el-table-column>
          </el-table>
          <p v-if="table.note" class="detail-related-note">{{ table.note }}</p>
          <el-empty v-if="table.rows.length === 0" description="后端当前没有返回关联记录" :image-size="72" />
        </el-tab-pane>
      </el-tabs>
    </section>

    <el-dialog v-model="dialogVisible" :title="activeAction?.label" width="520px" :close-on-click-modal="false" destroy-on-close>
      <el-alert :title="activeAction?.description" type="warning" :closable="false" show-icon />
      <p class="action-recovery"><strong>恢复路径：</strong>{{ activeAction?.recovery }}</p>
      <el-alert v-if="formError" :title="formError" type="error" :closable="false" show-icon class="detail-action-error" />
      <el-form label-position="top">
        <el-form-item v-for="field in activeAction?.fields" :key="field.key" :label="field.label" :required="field.required" :error="fieldErrors.get(field.key)">
          <el-select
            v-if="field.type === 'select'"
            :model-value="actionValues.get(field.key)"
            :placeholder="field.placeholder"
            filterable
            @update:model-value="(value: string) => updateValue(field.key, value)"
          >
            <el-option v-for="option in field.options" :key="option.value" :label="option.label" :value="option.value" />
            <template #empty><p class="muted">暂无可选项，请先完成对应的上游配置。</p></template>
          </el-select>
          <el-input
            v-else
            :model-value="actionValues.get(field.key)"
            :type="field.type === 'textarea' ? 'textarea' : 'text'"
            :inputmode="field.type === 'number' ? 'decimal' : undefined"
            :rows="field.type === 'textarea' ? 4 : undefined"
            :placeholder="field.placeholder"
            @update:model-value="(value: string) => updateValue(field.key, value)"
          />
        </el-form-item>
        <el-form-item v-if="expectedConfirmation" label="二次确认" required :error="confirmationError">
          <el-input v-model="confirmation" :placeholder="`请输入 ${expectedConfirmation}`" @input="confirmationError = ''" />
          <p class="confirm-hint">
            请输入 <span>{{ expectedConfirmation }}</span> 确认操作对象。
          </p>
        </el-form-item>
      </el-form>
      <template #footer
        ><el-button @click="dialogVisible = false">取消</el-button
        ><el-button :type="activeAction?.tone" :loading="actionSubmitting" @click="executeAction">确认执行</el-button></template
      >
    </el-dialog>
  </section>
</template>
