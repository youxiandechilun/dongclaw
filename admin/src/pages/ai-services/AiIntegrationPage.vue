<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref } from "vue";
import { useRouter } from "vue-router";
import { CircleCheck, Connection, Key, MagicStick, PriceTag, RefreshRight, Setting, Warning } from "@element-plus/icons-vue";
import { ElMessage } from "element-plus";
import type { InputInstance } from "element-plus";
import { describeError } from "@/api/core/errors";
import {
  createAiIntegration,
  listAiIntegrations,
  listAiProviders,
  synchronizeAiIntegration,
  type AiIntegrationCreateInput,
  type AiIntegrationResult,
  type AiIntegrationSummary,
  type AiProviderDefinition,
} from "@/api/modules/ai-integrations";
import { formatDateTime } from "@/utils/format";
import { useAuthStore } from "@/stores/auth";
import { providerMarks, statusType } from "./ai-integration-display";
import "./ai-integration.css";
import "./ai-integration-list.css";

const router = useRouter();
const auth = useAuthStore();
const providers = ref<readonly AiProviderDefinition[]>([]);
const integrations = ref<readonly AiIntegrationSummary[]>([]);
const loading = ref(true);
const submitting = ref(false);
const synchronizingId = ref("");
const loadError = ref("");
const operationResult = ref<{ readonly kind: "create" | "synchronize"; readonly data: AiIntegrationResult } | null>(null);
const advancedOpen = ref<string[]>([]);
const displayNameInput = ref<InputInstance>();
const apiKeyInput = ref<InputInstance>();
const baseUriInput = ref<InputInstance>();
const validationModelInput = ref<InputInstance>();
const fieldErrors = reactive({ displayName: "", apiKey: "", baseUri: "", validationModel: "" });
const form = reactive<AiIntegrationCreateInput>({
  providerCode: "VOLCENGINE_ARK",
  displayName: "火山方舟生产服务",
  baseUri: "",
  apiKey: "",
  validationModelIdentifier: "",
  setAsDefaultRoutes: true,
  importKnownMediaModels: true,
});
const selectedProvider = computed(() => providers.value.find((item) => item.code === form.providerCode));
const customProvider = computed(() => selectedProvider.value?.baseUriEditable ?? false);
const activeCount = computed(() => integrations.value.filter((item) => item.status === "ACTIVE").length);
const formUnavailable = computed(() => loading.value || submitting.value || !!loadError.value || !providers.value.length);

function selectProvider(provider: AiProviderDefinition): void {
  if (!provider.code) return;
  form.providerCode = provider.code;
  form.displayName = `${provider.displayName ?? "AI 服务"}生产服务`;
  form.baseUri = provider.defaultBaseUri ?? "";
  form.validationModelIdentifier = provider.validationModelRequired ? "" : provider.defaultValidationModel ?? "";
  form.importKnownMediaModels = provider.code === "VOLCENGINE_ARK";
  advancedOpen.value = provider.baseUriEditable ? ["advanced"] : [];
  operationResult.value = null;
  clearErrors();
}

async function load(): Promise<void> {
  loading.value = true;
  loadError.value = "";
  try {
    const [providerItems, integrationItems] = await Promise.all([listAiProviders(), listAiIntegrations()]);
    if (!providerItems.length) throw new Error("后端没有返回可用的 AI 服务商，请检查服务商目录配置。");
    providers.value = providerItems;
    integrations.value = integrationItems;
    const selected = providerItems.find((item) => item.code === form.providerCode) ?? providerItems[0];
    if (selected && !form.baseUri) selectProvider(selected);
  } catch (error) {
    loadError.value = describeError(error);
  } finally {
    loading.value = false;
  }
}

function clearErrors(): void {
  fieldErrors.displayName = "";
  fieldErrors.apiKey = "";
  fieldErrors.baseUri = "";
  fieldErrors.validationModel = "";
}

async function focusInvalid(field: "displayName" | "apiKey" | "baseUri" | "validationModel"): Promise<void> {
  if (field === "baseUri" || field === "validationModel") advancedOpen.value = ["advanced"];
  await nextTick();
  const inputs = { displayName: displayNameInput, apiKey: apiKeyInput, baseUri: baseUriInput, validationModel: validationModelInput };
  inputs[field].value?.focus();
}

function validate(): boolean {
  clearErrors();
  if (!selectedProvider.value) {
    ElMessage.error("服务商目录不可用，请重新加载后再提交密钥。");
    return false;
  }
  if (!form.displayName.trim()) {
    fieldErrors.displayName = "请填写这组 AI 服务在后台显示的名称。";
    void focusInvalid("displayName");
    return false;
  }
  if (!form.apiKey.trim()) {
    fieldErrors.apiKey = "请粘贴服务商提供的 API Key。";
    void focusInvalid("apiKey");
    return false;
  }
  if (customProvider.value && !form.baseUri?.trim()) {
    fieldErrors.baseUri = "兼容服务需要填写 HTTPS 接口地址。";
    void focusInvalid("baseUri");
    return false;
  }
  if (selectedProvider.value?.validationModelRequired && !form.validationModelIdentifier?.trim()) {
    fieldErrors.validationModel = "请填写一个确实可调用的文本模型标识。";
    void focusInvalid("validationModel");
    return false;
  }
  return true;
}

async function submit(): Promise<void> {
  if (formUnavailable.value || !validate()) return;
  submitting.value = true;
  operationResult.value = null;
  try {
    const data = await createAiIntegration({
      ...form,
      displayName: form.displayName.trim(),
      baseUri: form.baseUri?.trim() || undefined,
      apiKey: form.apiKey.trim(),
      validationModelIdentifier: form.validationModelIdentifier?.trim() || undefined,
    });
    operationResult.value = { kind: "create", data };
    form.apiKey = "";
    ElMessage.success("AI 服务已完成检测并接入。");
    await load();
  } catch (error) {
    ElMessage.error(describeError(error));
  } finally {
    submitting.value = false;
  }
}

async function synchronize(item: AiIntegrationSummary): Promise<void> {
  if (!item.integrationId || item.status !== "ACTIVE" || synchronizingId.value || submitting.value) return;
  synchronizingId.value = item.integrationId;
  try {
    const data = await synchronizeAiIntegration(item.integrationId);
    operationResult.value = { kind: "synchronize", data };
    ElMessage.success(data.models?.length ? `新增 ${data.models.length} 个模型。` : "模型目录已经是最新版本。");
    await load();
  } catch (error) {
    ElMessage.error(describeError(error));
  } finally {
    synchronizingId.value = "";
  }
}

function handleRefresh(): void {
  void load();
}

onMounted(() => {
  window.addEventListener("dongclaw:refresh-page", handleRefresh);
  void load();
});
onBeforeUnmount(() => window.removeEventListener("dongclaw:refresh-page", handleRefresh));
</script>

<template>
  <section class="ai-integration-page">
    <header class="page-heading integration-heading">
      <div>
        <h1>AI 服务接入</h1>
        <p>预设服务商只需密钥；兼容服务还需要接口地址和校验模型。系统会自动配置可确认的成本价与积分规则，无法核验的价格保持未配置。</p>
      </div>
      <div class="page-actions">
        <span class="integration-active"><b>{{ activeCount }}</b> 组服务正在运行</span>
        <el-button :icon="Setting" @click="router.push('/product/ai-services/advanced')">高级配置</el-button>
      </div>
    </header>

    <el-alert v-if="loadError" :title="loadError" type="error" :closable="false" show-icon class="integration-error">
      <template #default>
        <el-button size="small" :loading="loading" :disabled="submitting || !!synchronizingId" @click="load">重新加载</el-button>
      </template>
    </el-alert>

    <div class="surface integration-composer" v-loading="loading">
      <nav class="provider-strip" aria-label="选择 AI 服务商">
        <button
          v-for="provider in providers"
          :key="provider.code"
          type="button"
          class="provider-choice"
          :data-testid="`provider-${provider.code}`"
          :class="{ selected: provider.code === form.providerCode }"
          :aria-pressed="provider.code === form.providerCode"
          :disabled="formUnavailable"
          @click="selectProvider(provider)"
        >
          <span class="provider-mark">{{ providerMarks[provider.code!] }}</span>
          <span><b>{{ provider.displayName }}</b><small>{{ provider.description }}</small></span>
          <el-icon v-if="provider.code === form.providerCode"><CircleCheck /></el-icon>
        </button>
      </nav>

      <div class="integration-body">
        <form class="connection-form" :aria-busy="submitting" @submit.prevent="submit">
          <h2>填写一次，整套配置自动生成</h2>
          <p>密钥只会加密写入安全凭据，接口和页面都不会回显明文。</p>

          <label class="integration-field">
            <span>服务名称</span>
            <el-input ref="displayNameInput" v-model="form.displayName" data-testid="display-name" maxlength="128" :disabled="formUnavailable" :class="{ 'is-field-error': fieldErrors.displayName }" :aria-invalid="Boolean(fieldErrors.displayName)" aria-describedby="display-name-error" placeholder="例如：火山方舟生产服务" @input="fieldErrors.displayName = ''" />
            <small v-if="fieldErrors.displayName" id="display-name-error" class="field-error" role="alert">{{ fieldErrors.displayName }}</small>
          </label>
          <label class="integration-field">
            <span>API Key</span>
            <el-input ref="apiKeyInput" v-model="form.apiKey" data-testid="api-key" type="password" show-password autocomplete="new-password" :disabled="formUnavailable" :class="{ 'is-field-error': fieldErrors.apiKey }" :aria-invalid="Boolean(fieldErrors.apiKey)" aria-describedby="api-key-error" placeholder="粘贴服务商提供的密钥" @input="fieldErrors.apiKey = ''" />
            <small v-if="fieldErrors.apiKey" id="api-key-error" class="field-error" role="alert">{{ fieldErrors.apiKey }}</small>
          </label>

          <el-collapse v-model="advancedOpen" class="advanced-fields" :data-expanded="advancedOpen.includes('advanced')">
            <el-collapse-item name="advanced" title="高级选项">
              <label class="integration-field">
                <span>接口地址</span>
                <el-input ref="baseUriInput" v-model="form.baseUri" data-testid="base-uri" :readonly="!customProvider" :disabled="formUnavailable" :class="{ 'is-field-error': fieldErrors.baseUri }" :aria-invalid="Boolean(fieldErrors.baseUri)" aria-describedby="base-uri-error base-uri-help" placeholder="https://api.example.com/v1/" @input="fieldErrors.baseUri = ''" />
                <small v-if="fieldErrors.baseUri" id="base-uri-error" class="field-error" role="alert">{{ fieldErrors.baseUri }}</small>
                <small id="base-uri-help">{{ customProvider ? "仅允许 HTTPS 公网地址。" : "官方地址由系统维护，避免误配和请求劫持。" }}</small>
              </label>
              <label class="integration-field">
                <span>文本校验模型</span>
                <el-input ref="validationModelInput" v-model="form.validationModelIdentifier" data-testid="validation-model" :disabled="formUnavailable" :class="{ 'is-field-error': fieldErrors.validationModel }" :aria-invalid="Boolean(fieldErrors.validationModel)" aria-describedby="validation-model-error validation-model-help" :placeholder="selectedProvider?.defaultValidationModel || '例如：model-chat'" @input="fieldErrors.validationModel = ''" />
                <small v-if="fieldErrors.validationModel" id="validation-model-error" class="field-error" role="alert">{{ fieldErrors.validationModel }}</small>
                <small id="validation-model-help">已知服务会自动选择；自定义服务需要填写一个确实可调用的文本模型。</small>
              </label>
              <div class="switch-row">
                <span><b>设为默认路由</b><small>自动替换文本、视觉、生图和视频场景的当前路由。</small></span>
                <el-switch v-model="form.setAsDefaultRoutes" aria-label="设为默认路由" :disabled="formUnavailable" />
              </div>
              <div class="switch-row">
                <span><b>补充已知媒体模型</b><small>为火山方舟补充系统维护的生图和视频模型目录。</small></span>
                <el-switch v-model="form.importKnownMediaModels" aria-label="补充已知媒体模型" :disabled="formUnavailable" />
              </div>
            </el-collapse-item>
          </el-collapse>

          <el-button class="connect-action" data-testid="connect" type="primary" native-type="submit" size="large" :loading="submitting" :disabled="formUnavailable">
            {{ submitting ? "正在检测并生成整套配置…" : "检测并一键接入" }}
          </el-button>
          <p v-if="submitting" class="submit-note">正在调用真实模型端点完成最小鉴权检测，请不要关闭页面。失败时本次数据库写入会全部撤销。</p>
        </form>

        <aside class="automation-summary">
          <h2>系统会自动完成</h2>
          <ul>
            <li><el-icon><Key /></el-icon><span><b>安全凭据</b><small>加密保存，不回读明文</small></span></li>
            <li><el-icon><Connection /></el-icon><span><b>服务连接与模型</b><small>读取模型目录并匹配已验证能力</small></span></li>
            <li><el-icon><MagicStick /></el-icon><span><b>场景与自动路由</b><small>文字、视觉、生图、视频分别匹配</small></span></li>
            <li><el-icon><PriceTag /></el-icon><span><b>可核验成本与积分</b><small>有明确价格来源时，按 60% 目标利润率补齐规则</small></span></li>
          </ul>
          <div class="safety-note"><el-icon><Warning /></el-icon><span>图片和视频能力来自已维护目录，不会在接入时生成收费内容。未知价格不会被系统猜测或覆盖。</span></div>
        </aside>
      </div>
    </div>

    <section v-if="operationResult" class="surface integration-result" data-testid="operation-result" aria-live="polite">
      <div><el-icon><CircleCheck /></el-icon><span><h2>{{ operationResult.kind === "create" ? "接入完成" : "模型同步完成" }}</h2><p>{{ operationResult.kind === "create" ? `已新增 ${operationResult.data.models?.length ?? 0} 个模型；可以继续同步目录，或进入高级配置调整单项。` : operationResult.data.models?.length ? `本次新增 ${operationResult.data.models.length} 个模型。` : "模型目录已经是最新版本。" }}</p></span></div>
      <div v-if="operationResult.data.models?.length" class="result-models">
        <span v-for="model in operationResult.data.models" :key="model.modelId"><b>{{ model.displayName }}</b><small>{{ model.capabilities?.join(" · ") }}</small></span>
      </div>
      <el-alert v-for="warning in operationResult.data.warnings" :key="warning" :title="warning" type="warning" :closable="false" show-icon />
    </section>

    <section class="integration-list-section">
      <header><div><h2>已接入服务</h2><p>从一处查看运行状态和配置完整度。</p></div><el-button :icon="RefreshRight" :loading="loading" :disabled="submitting || !!synchronizingId" @click="load">刷新</el-button></header>
      <div v-if="!loading && !loadError && !integrations.length" class="surface integration-empty">
        <el-icon><Connection /></el-icon><h3>还没有接入 AI 服务</h3><p>在上方选择服务商并填写密钥，系统会完成剩余配置。</p>
      </div>
      <div v-else-if="!loadError" class="surface integration-table" :aria-busy="loading">
        <p v-if="loading" class="integration-loading" role="status">正在加载已接入服务…</p>
        <div v-for="item in integrations" :key="item.integrationId" class="integration-row">
          <span class="provider-mark">{{ item.providerCode ? providerMarks[item.providerCode] : "AI" }}</span>
          <span class="integration-name"><b>{{ item.displayName }}</b><small>{{ item.providerName }} · {{ item.baseUri }}</small></span>
          <span class="integration-stat"><b>{{ item.modelCount ?? 0 }}</b><small>模型</small></span>
          <span class="integration-stat"><b>{{ item.routeCount ?? 0 }}</b><small>当前路由</small></span>
          <span class="integration-stat"><b>{{ item.pricedModelCount ?? 0 }}</b><small>已定价</small></span>
          <span class="integration-time"><small>最近校验</small>{{ formatDateTime(item.lastValidatedAt) }}</span>
          <el-tag :type="statusType(item.status)" effect="light">{{ auth.labelForCode(item.status ?? "UNKNOWN") }}</el-tag>
          <el-button text :data-testid="`synchronize-${item.integrationId}`" :loading="synchronizingId === item.integrationId" :disabled="item.status !== 'ACTIVE' || !!synchronizingId || submitting" :title="item.status === 'ACTIVE' ? '从服务商重新读取模型目录' : '仅生效中的服务可以同步模型'" @click="synchronize(item)">同步模型</el-button>
        </div>
      </div>
    </section>
  </section>
</template>
